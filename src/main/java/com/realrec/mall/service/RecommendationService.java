package com.realrec.mall.service;

import com.realrec.mall.domain.Behavior;
import com.realrec.mall.domain.BehaviorType;
import com.realrec.mall.domain.Product;
import com.realrec.mall.repo.BehaviorRepository;
import com.realrec.mall.repo.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class RecommendationService {

    public static final double WEIGHT_CF = 0.45;
    public static final double WEIGHT_CONTENT = 0.35;
    public static final double WEIGHT_HOT = 0.20;
    /** 行为窗口：只统计近 7 天数据，避免历史全量参与计算。 */
    private static final int WINDOW_DAYS = 7;
    /** 热度窗口：指数衰减 2 天后权重仅剩 0.37，只加载近 2 天行为即可。 */
    private static final int HOT_WINDOW_DAYS = 2;

    private final ProductRepository productRepository;
    private final BehaviorRepository behaviorRepository;

    /** 商品目录运行期只读，缓存后避免首页一次渲染里多次 findAll（实验五性能优化）。 */
    private volatile List<Product> catalog;

    private List<Product> catalog() {
        List<Product> current = catalog;
        if (current == null) {
            current = List.copyOf(productRepository.findAll());
            catalog = current;
        }
        return current;
    }

    public RecommendationService(ProductRepository productRepository,
                                 BehaviorRepository behaviorRepository) {
        this.productRepository = productRepository;
        this.behaviorRepository = behaviorRepository;
    }

    @Transactional(readOnly = true)
    public RecommendationResult recommend(Long userId, int limit) {
        return recommend(userId, limit, 0);
    }

    @Transactional(readOnly = true)
    public RecommendationResult recommend(Long userId, int limit, int offset) {
        return recommend(userId, limit, offset, WEIGHT_CF, WEIGHT_CONTENT, WEIGHT_HOT);
    }

    @Transactional(readOnly = true)
    public RecommendationResult recommend(Long userId, int limit, int offset,
                                          double weightCf, double weightContent, double weightHot) {
        double weightSum = weightCf + weightContent + weightHot;
        if (weightSum <= 0) {
            weightCf = WEIGHT_CF;
            weightContent = WEIGHT_CONTENT;
            weightHot = WEIGHT_HOT;
        } else {
            weightCf /= weightSum;
            weightContent /= weightSum;
            weightHot /= weightSum;
        }
        long started = System.nanoTime();
        LocalDateTime since = LocalDateTime.now().minusDays(WINDOW_DAYS);
        LocalDateTime hotSince = LocalDateTime.now().minusDays(HOT_WINDOW_DAYS);
        List<Product> products = catalog();
        List<Behavior> mineAll = behaviorRepository.findByUserIdOrderByCreatedAtDesc(userId);
        List<Behavior> hotWindow = behaviorRepository.findByCreatedAtAfterOrderByCreatedAtDesc(hotSince);
        Map<Long, Product> productMap = products.stream()
                .collect(Collectors.toMap(Product::getId, p -> p));

        List<Behavior> mine = mineAll.stream()
                .filter(b -> b.getType() != BehaviorType.DISLIKE)
                .sorted(Comparator.comparing(Behavior::getCreatedAt).reversed())
                .toList();

        boolean coldStart = mine.isEmpty();
        Map<Long, Double> cf = new HashMap<>();
        Map<Long, Double> content = new HashMap<>();
        Map<Long, Double> hot = new HashMap<>();
        Map<Long, Long> cfSource = new HashMap<>();
        Map<Long, Double> cfSourceScore = new HashMap<>();
        Map<Long, String> contentTopTag = new HashMap<>();

        if (!coldStart) {
            buildCf(mine, userId, since, cf, cfSource, cfSourceScore);
            buildContent(mine, products, content, contentTopTag);
        }
        buildHot(hotWindow, hot);

        normalize(cf);
        normalize(content);
        normalize(hot);

        Set<Long> seen = new HashSet<>();
        mineAll.forEach(b -> seen.add(b.getProductId()));

        Set<String> allowedCategories = new HashSet<>();
        if (!coldStart) {
            Map<String, Double> catWeights = new HashMap<>();
            for (Behavior b : mine) {
                Product p = productMap.get(b.getProductId());
                if (p != null) {
                    catWeights.merge(p.getCategoryKey(),
                            b.getType().getWeight() * recency(b, 6), Double::sum);
                }
            }
            catWeights.entrySet().stream()
                    .sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                    .limit(4)
                    .forEach(e -> allowedCategories.add(e.getKey()));
        }

        List<Recommendation> scored = new ArrayList<>();
        for (Product p : products) {
            if (seen.contains(p.getId())) {
                continue;
            }
            double c = cf.getOrDefault(p.getId(), 0.0);
            double t = content.getOrDefault(p.getId(), 0.0);
            double h = hot.getOrDefault(p.getId(), 0.0);
            if (!coldStart && t < 0.05 && !allowedCategories.contains(p.getCategoryKey())) {
                continue;
            }
            double fused = weightCf * c + weightContent * t + weightHot * h;
            if (fused <= 0.0001) {
                continue;
            }
            String channel = dominantChannel(c, t, h);
            String reason = reasonFor(channel, p, cfSource.get(p.getId()), productMap,
                    contentTopTag.get(p.getId()), coldStart);
            scored.add(new Recommendation(p, fused, channel, reason, c, t, h));
        }

        if (scored.isEmpty()) {
            coldStart = true;
            for (Product p : products) {
                if (seen.contains(p.getId())) {
                    continue;
                }
                double h = hot.getOrDefault(p.getId(), 0.0);
                scored.add(new Recommendation(p, h, "COLD", "新用户热门精选", 0, 0, h));
            }
        }

        scored.sort(Comparator.comparingDouble(Recommendation::getScore).reversed()
                .thenComparing(r -> r.getProduct().getId()));

        List<Recommendation> rotated = rotate(scored, offset);
        List<Recommendation> picked = diversify(rotated, limit, coldStart);

        Map<String, Long> channelCounts = picked.stream()
                .collect(Collectors.groupingBy(Recommendation::getChannel,
                        LinkedHashMap::new, Collectors.counting()));

        long latencyMs = Math.max(0, (System.nanoTime() - started) / 1_000_000);
        return new RecommendationResult(picked, latencyMs, coldStart, channelCounts, LocalDateTime.now());
    }

    private void buildCf(List<Behavior> mine, Long meId, LocalDateTime since,
                         Map<Long, Double> cf, Map<Long, Long> cfSource,
                         Map<Long, Double> cfSourceScore) {
        if (mine.isEmpty()) {
            return;
        }
        Map<Long, Double> myWeights = new HashMap<>();
        for (Behavior b : mine) {
            myWeights.merge(b.getProductId(), b.getType().getWeight() * recency(b, 5), Double::sum);
        }
        Set<Long> myProducts = myWeights.keySet();

        // 优化点：先在数据库里按共同商品裁剪相似用户，避免把全站行为装入 JVM。
        List<Long> similarUserIds = behaviorRepository.findSimilarUserIds(meId, myProducts, since, 2);
        if (similarUserIds.isEmpty()) {
            similarUserIds = behaviorRepository.findSimilarUserIds(meId, myProducts, since, 1);
        }
        if (similarUserIds.isEmpty()) {
            return;
        }
        List<Behavior> theirs = behaviorRepository.findByUserIdInAndCreatedAtAfter(similarUserIds, since);
        Map<Long, List<Behavior>> byUser = theirs.stream()
                .filter(b -> b.getType() != BehaviorType.DISLIKE)
                .collect(Collectors.groupingBy(Behavior::getUserId));

        accumulateCf(byUser, myWeights, myProducts, cf, cfSource, cfSourceScore, 2);
        if (cf.isEmpty()) {
            accumulateCf(byUser, myWeights, myProducts, cf, cfSource, cfSourceScore, 1);
        }
    }

    private void accumulateCf(Map<Long, List<Behavior>> byUser,
                              Map<Long, Double> myWeights, Set<Long> myProducts,
                              Map<Long, Double> cf, Map<Long, Long> cfSource,
                              Map<Long, Double> cfSourceScore, int minShared) {
        for (Map.Entry<Long, List<Behavior>> entry : byUser.entrySet()) {
            List<Behavior> theirs = entry.getValue();
            Set<Long> theirProducts = theirs.stream()
                    .map(Behavior::getProductId)
                    .collect(Collectors.toSet());
            List<Long> shared = theirProducts.stream()
                    .filter(myProducts::contains)
                    .toList();
            if (shared.size() < minShared) {
                continue;
            }
            double sharedWeight = 0;
            Long source = null;
            double sourceWeight = 0;
            for (Long pid : shared) {
                double w = myWeights.getOrDefault(pid, 0.0);
                sharedWeight += w;
                if (w > sourceWeight) {
                    sourceWeight = w;
                    source = pid;
                }
            }
            if (sharedWeight <= 0 || source == null) {
                continue;
            }
            double similarity = 1 + 0.25 * Math.min(shared.size(), 4);
            for (Behavior other : theirs) {
                if (myProducts.contains(other.getProductId())) {
                    continue;
                }
                double contribution = sharedWeight * similarity
                        * other.getType().getWeight() * recency(other, 7);
                if (contribution <= 0) {
                    continue;
                }
                cf.merge(other.getProductId(), contribution, Double::sum);
                double best = cfSourceScore.getOrDefault(other.getProductId(), -1.0);
                if (contribution > best) {
                    cfSourceScore.put(other.getProductId(), contribution);
                    cfSource.put(other.getProductId(), source);
                }
            }
        }
    }

    private void buildContent(List<Behavior> mine, List<Product> products,
                              Map<Long, Double> content, Map<Long, String> contentTopTag) {
        Map<String, Double> tagAffinity = new HashMap<>();
        Map<String, Double> categoryAffinity = new HashMap<>();
        Map<Long, Product> productMap = products.stream()
                .collect(Collectors.toMap(Product::getId, p -> p));

        for (Behavior b : mine) {
            Product p = productMap.get(b.getProductId());
            if (p == null) {
                continue;
            }
            double weight = b.getType().getWeight() * recency(b, 6);
            for (String tag : tagsOf(p)) {
                tagAffinity.merge(tag, weight, Double::sum);
            }
            categoryAffinity.merge(p.getCategoryKey(), weight * 0.9, Double::sum);
        }

        for (Product p : products) {
            double score = categoryAffinity.getOrDefault(p.getCategoryKey(), 0.0);
            String topTag = null;
            double topTagScore = 0;
            for (String tag : tagsOf(p)) {
                double t = tagAffinity.getOrDefault(tag, 0.0);
                score += t;
                if (t > topTagScore) {
                    topTagScore = t;
                    topTag = tag;
                }
            }
            if (score > 0) {
                content.put(p.getId(), score);
                if (topTag != null) {
                    contentTopTag.put(p.getId(), topTag);
                }
            }
        }
    }

    private void buildHot(List<Behavior> all, Map<Long, Double> hot) {
        for (Behavior b : all) {
            if (b.getType() == BehaviorType.DISLIKE) {
                continue;
            }
            long minutes = minutesSince(b);
            if (minutes > 7 * 24 * 60L) {
                continue;
            }
            double score = b.getType().getWeight() * Math.exp(-minutes / (60.0 * 24 * 2));
            hot.merge(b.getProductId(), score, Double::sum);
        }
    }

    private String dominantChannel(double cf, double content, double hot) {
        if (cf >= content && cf >= hot) {
            return "CF";
        }
        if (content >= hot) {
            return "CONTENT";
        }
        return "HOT";
    }

    private String reasonFor(String channel, Product candidate, Long sourceId,
                             Map<Long, Product> productMap, String topTag, boolean coldStart) {
        if (coldStart) {
            return "新用户热门精选";
        }
        return switch (channel) {
            case "CF" -> {
                Product source = sourceId == null ? null : productMap.get(sourceId);
                if (source == null) {
                    yield "相似用户也在看";
                }
                yield source.getCategoryKey().equals(candidate.getCategoryKey())
                        ? "看过「" + source.getName() + "」的用户也喜欢"
                        : "相似用户也在看";
            }
            case "CONTENT" -> topTag == null
                    ? "和你常逛的「" + candidate.getCategory() + "」同类"
                    : "与你喜欢的「" + topTag + "」相近";
            default -> "近 24 小时热度上升";
        };
    }

    private List<Recommendation> diversify(List<Recommendation> sorted, int limit, boolean coldStart) {
        List<Recommendation> picked = new ArrayList<>();
        Map<String, Integer> perCategory = new HashMap<>();
        int cap = 2;
        for (Recommendation r : sorted) {
            if (picked.size() >= limit) {
                break;
            }
            String key = r.getProduct().getCategoryKey();
            int used = perCategory.getOrDefault(key, 0);
            if (used < cap) {
                picked.add(r);
                perCategory.put(key, used + 1);
            }
        }
        if (picked.size() < limit) {
            int fillCap = Math.max(3, cap + 1);
            for (Recommendation r : sorted) {
                if (picked.size() >= limit) {
                    break;
                }
                if (!picked.contains(r)) {
                    String key = r.getProduct().getCategoryKey();
                    if (perCategory.getOrDefault(key, 0) < fillCap) {
                        picked.add(r);
                        perCategory.merge(key, 1, Integer::sum);
                    }
                }
            }
        }
        if (picked.size() < limit) {
            for (Recommendation r : sorted) {
                if (picked.size() >= limit) {
                    break;
                }
                if (!picked.contains(r)) {
                    picked.add(r);
                }
            }
        }
        return picked;
    }

    private List<Recommendation> rotate(List<Recommendation> list, int offset) {
        if (offset <= 0 || list.size() <= 1) {
            return list;
        }
        int shift = offset % list.size();
        List<Recommendation> rotated = new ArrayList<>(list.subList(shift, list.size()));
        rotated.addAll(list.subList(0, shift));
        return rotated;
    }

    @Transactional(readOnly = true)
    public Recommendation explain(Long userId, Product product) {
        LocalDateTime since = LocalDateTime.now().minusDays(WINDOW_DAYS);
        LocalDateTime hotSince = LocalDateTime.now().minusDays(HOT_WINDOW_DAYS);
        List<Product> products = catalog();
        List<Behavior> hotWindow = behaviorRepository.findByCreatedAtAfterOrderByCreatedAtDesc(hotSince);
        Map<Long, Product> productMap = products.stream()
                .collect(Collectors.toMap(Product::getId, p -> p));
        List<Behavior> mine = behaviorRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .filter(b -> b.getType() != BehaviorType.DISLIKE)
                .toList();

        Map<Long, Double> cf = new HashMap<>();
        Map<Long, Double> content = new HashMap<>();
        Map<Long, Double> hot = new HashMap<>();
        Map<Long, Long> cfSource = new HashMap<>();
        Map<Long, Double> cfSourceScore = new HashMap<>();
        Map<Long, String> contentTopTag = new HashMap<>();
        if (!mine.isEmpty()) {
            buildCf(mine, userId, since, cf, cfSource, cfSourceScore);
            buildContent(mine, products, content, contentTopTag);
        }
        buildHot(hotWindow, hot);
        normalize(cf);
        normalize(content);
        normalize(hot);

        double c = cf.getOrDefault(product.getId(), 0.0);
        double t = content.getOrDefault(product.getId(), 0.0);
        double h = hot.getOrDefault(product.getId(), 0.0);
        boolean cold = mine.isEmpty();
        if (cold) {
            return new Recommendation(product, h, "COLD", "新用户热门精选", 0, 0, h);
        }
        String channel = dominantChannel(c, t, h);
        if (c + t + h <= 0.0001) {
            List<String> top = topTags(userId, 3);
            String tag = top.isEmpty() ? "你的浏览" : top.get(0);
            return new Recommendation(product, 0.35, "CONTENT",
                    "与你喜欢的「" + tag + "」相近", 0, 0.35, 0);
        }
        String reason = reasonFor(channel, product, cfSource.get(product.getId()), productMap,
                contentTopTag.get(product.getId()), false);
        double fused = WEIGHT_CF * c + WEIGHT_CONTENT * t + WEIGHT_HOT * h;
        return new Recommendation(product, fused, channel, reason, c, t, h);
    }

    @Transactional(readOnly = true)
    public List<Recommendation> similar(Product product, int limit) {
        LocalDateTime hotSince = LocalDateTime.now().minusDays(HOT_WINDOW_DAYS);
        List<Product> products = catalog();
        List<Behavior> hotWindow = behaviorRepository.findByCreatedAtAfterOrderByCreatedAtDesc(hotSince);
        Map<Long, Double> hot = new HashMap<>();
        buildHot(hotWindow, hot);
        normalize(hot);

        Set<String> baseTags = new HashSet<>(tagsOf(product));
        List<Recommendation> scored = new ArrayList<>();
        for (Product p : products) {
            if (p.getId().equals(product.getId())) {
                continue;
            }
            Set<String> tags = new HashSet<>(tagsOf(p));
            long shared = tags.stream().filter(baseTags::contains).count();
            double score = shared * 1.0 + (p.getCategoryKey().equals(product.getCategoryKey()) ? 1.6 : 0);
            score += hot.getOrDefault(p.getId(), 0.0) * 0.4;
            if (score <= 0) {
                continue;
            }
            String topTag = tags.stream().filter(baseTags::contains).findFirst().orElse(null);
            String reason = topTag != null
                    ? "与「" + topTag + "」标签相近"
                    : "同类目热门";
            double normalized = Math.min(1.0, score / 4.0);
            scored.add(new Recommendation(p, normalized, "CONTENT", reason,
                    0, Math.min(1.0, score / 4.0), hot.getOrDefault(p.getId(), 0.0)));
        }
        scored.sort(Comparator.comparingDouble(Recommendation::getScore).reversed()
                .thenComparing(r -> r.getProduct().getId()));
        return scored.stream().limit(limit).toList();
    }

    @Transactional(readOnly = true)
    public List<Recommendation> becauseYouViewed(Long userId, int limit) {
        List<Behavior> mine = behaviorRepository.findByUserIdOrderByCreatedAtDesc(userId);
        Product last = null;
        Map<Long, Product> productMap = catalog().stream()
                .collect(Collectors.toMap(Product::getId, p -> p));
        for (Behavior b : mine) {
            if (b.getType() != BehaviorType.DISLIKE) {
                last = productMap.get(b.getProductId());
                if (last != null) {
                    break;
                }
            }
        }
        if (last == null) {
            return List.of();
        }
        List<Recommendation> similar = similar(last, limit);
        List<Recommendation> result = new ArrayList<>();
        for (Recommendation r : similar) {
            result.add(new Recommendation(r.getProduct(), r.getScore(), "CONTENT",
                    "因为你看过「" + last.getName() + "」", r.getCfScore(), r.getContentScore(), r.getHotScore()));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public List<Product> recentlyViewed(Long userId, int limit) {
        List<Behavior> mine = behaviorRepository.findByUserIdOrderByCreatedAtDesc(userId);
        Map<Long, Product> productMap = catalog().stream()
                .collect(Collectors.toMap(Product::getId, p -> p));
        Map<Long, Product> unique = new LinkedHashMap<>();
        for (Behavior b : mine) {
            if (b.getType() == BehaviorType.DISLIKE) {
                continue;
            }
            Product p = productMap.get(b.getProductId());
            if (p != null) {
                unique.putIfAbsent(p.getId(), p);
            }
            if (unique.size() >= limit) {
                break;
            }
        }
        return new ArrayList<>(unique.values());
    }

    @Transactional(readOnly = true)
    public List<String> topTags(Long userId, int limit) {
        List<Behavior> mine = behaviorRepository.findByUserIdOrderByCreatedAtDesc(userId);
        Map<Long, Product> productMap = catalog().stream()
                .collect(Collectors.toMap(Product::getId, p -> p));
        Map<String, Double> scores = new HashMap<>();
        for (Behavior b : mine) {
            if (b.getType() == BehaviorType.DISLIKE) {
                continue;
            }
            Product p = productMap.get(b.getProductId());
            if (p == null) {
                continue;
            }
            double w = b.getType().getWeight() * recency(b, 8);
            for (String tag : tagsOf(p)) {
                scores.merge(tag, w, Double::sum);
            }
        }
        return scores.entrySet().stream()
                .sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                .limit(limit)
                .map(Map.Entry::getKey)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Recommendation> hotList(int limit) {
        LocalDateTime hotSince = LocalDateTime.now().minusDays(HOT_WINDOW_DAYS);
        List<Product> products = catalog();
        List<Behavior> hotWindow = behaviorRepository.findByCreatedAtAfterOrderByCreatedAtDesc(hotSince);
        Map<Long, Double> hot = new HashMap<>();
        buildHot(hotWindow, hot);
        normalize(hot);
        return products.stream()
                .map(p -> new Recommendation(p, hot.getOrDefault(p.getId(), 0.0), "HOT",
                        "近 24 小时热度上升", 0, 0, hot.getOrDefault(p.getId(), 0.0)))
                .sorted(Comparator.comparingDouble(Recommendation::getScore).reversed())
                .limit(limit)
                .toList();
    }

    private double recency(Behavior b, double days) {
        long minutes = minutesSince(b);
        return Math.exp(-minutes / (60.0 * 24 * days));
    }

    private long minutesSince(Behavior b) {
        long minutes = Duration.between(b.getCreatedAt(), LocalDateTime.now()).toMinutes();
        return Math.max(0, minutes);
    }

    private void normalize(Map<Long, Double> map) {
        double max = map.values().stream().mapToDouble(Double::doubleValue).max().orElse(0);
        if (max > 0) {
            map.replaceAll((k, v) -> v / max);
        }
    }

    private List<String> tagsOf(Product p) {
        if (p.getTags() == null || p.getTags().isBlank()) {
            return List.of();
        }
        return java.util.Arrays.stream(p.getTags().split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }
}
