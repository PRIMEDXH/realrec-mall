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

@Service
public class UserInsightService {

    private final BehaviorRepository behaviorRepository;
    private final ProductRepository productRepository;
    private final ProductService productService;

    public UserInsightService(BehaviorRepository behaviorRepository,
                              ProductRepository productRepository,
                              ProductService productService) {
        this.behaviorRepository = behaviorRepository;
        this.productRepository = productRepository;
        this.productService = productService;
    }

    public record RepeatView(Product product, int count, LocalDateTime lastAt) {
        public String getReason() {
            return "最近看过 " + count + " 次";
        }

        public String getLastLabel() {
            long minutes = Math.max(0, Duration.between(lastAt, LocalDateTime.now()).toMinutes());
            if (minutes < 1) {
                return "刚刚";
            }
            if (minutes < 60) {
                return minutes + " 分钟前";
            }
            long hours = minutes / 60;
            if (hours < 24) {
                return hours + " 小时前";
            }
            return (hours / 24) + " 天前";
        }
    }

    public record CategoryStat(String key, String name, String color, long count,
                               double weight, int sharePercent) {
    }

    @Transactional(readOnly = true)
    public List<RepeatView> repeatViews(Long userId, int limit) {
        List<Behavior> mine = behaviorRepository.findByUserIdOrderByCreatedAtDesc(userId);
        Map<Long, Product> products = new HashMap<>();
        productRepository.findAll().forEach(p -> products.put(p.getId(), p));

        Set<Long> disliked = new HashSet<>();
        Map<Long, List<Behavior>> byProduct = new LinkedHashMap<>();
        for (Behavior b : mine) {
            if (b.getType() == BehaviorType.DISLIKE) {
                disliked.add(b.getProductId());
                continue;
            }
            if (b.getType() == BehaviorType.FAVORITE) {
                continue;
            }
            byProduct.computeIfAbsent(b.getProductId(), k -> new ArrayList<>()).add(b);
        }

        List<RepeatView> result = new ArrayList<>();
        for (Map.Entry<Long, List<Behavior>> entry : byProduct.entrySet()) {
            Product product = products.get(entry.getKey());
            if (product == null || disliked.contains(entry.getKey())) {
                continue;
            }
            List<Behavior> list = entry.getValue();
            long clicks = list.stream().filter(b -> b.getType() == BehaviorType.CLICK).count();
            long views = list.stream().filter(b -> b.getType() == BehaviorType.VIEW).count();
            if (clicks < 2 && views < 2) {
                continue;
            }
            LocalDateTime last = list.stream()
                    .map(Behavior::getCreatedAt)
                    .max(LocalDateTime::compareTo)
                    .orElse(LocalDateTime.now());
            result.add(new RepeatView(product, list.size(), last));
        }
        result.sort(Comparator.comparingInt(RepeatView::count).reversed()
                .thenComparing(RepeatView::lastAt, Comparator.reverseOrder()));
        return result.stream().limit(limit).toList();
    }

    @Transactional(readOnly = true)
    public List<CategoryStat> categoryStats(Long userId) {
        List<Behavior> mine = behaviorRepository.findByUserIdOrderByCreatedAtDesc(userId);
        Map<Long, Product> products = new HashMap<>();
        productRepository.findAll().forEach(p -> products.put(p.getId(), p));

        Map<String, Long> counts = new HashMap<>();
        Map<String, Double> weights = new HashMap<>();
        long total = 0;
        for (Behavior b : mine) {
            if (b.getType() == BehaviorType.DISLIKE) {
                continue;
            }
            Product p = products.get(b.getProductId());
            if (p == null) {
                continue;
            }
            counts.merge(p.getCategoryKey(), 1L, Long::sum);
            weights.merge(p.getCategoryKey(),
                    b.getType().getWeight() * recency(b), Double::sum);
            total++;
        }

        List<CategoryStat> result = new ArrayList<>();
        for (ProductService.Category category : productService.categories()) {
            long count = counts.getOrDefault(category.key(), 0L);
            double weight = weights.getOrDefault(category.key(), 0.0);
            int share = total == 0 ? 0 : (int) Math.round(count * 100.0 / total);
            result.add(new CategoryStat(category.key(), category.name(), category.color(),
                    count, weight, share));
        }
        result.sort(Comparator.comparingLong(CategoryStat::count).reversed()
                .thenComparing(CategoryStat::name));
        return result;
    }

    @Transactional(readOnly = true)
    public List<CategoryStat> favoriteCategories(Long userId, int limit) {
        return categoryStats(userId).stream()
                .filter(c -> c.count() > 0)
                .sorted(Comparator.comparingDouble(CategoryStat::weight).reversed())
                .limit(limit)
                .toList();
    }

    private double recency(Behavior b) {
        long minutes = Math.max(0, Duration.between(b.getCreatedAt(), LocalDateTime.now()).toMinutes());
        return Math.exp(-minutes / (60.0 * 24 * 7));
    }
}
