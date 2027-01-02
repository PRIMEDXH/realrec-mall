package com.realrec.mall.web;

import com.realrec.mall.domain.Behavior;
import com.realrec.mall.domain.BehaviorType;
import com.realrec.mall.domain.Product;
import com.realrec.mall.domain.User;
import com.realrec.mall.service.BehaviorService;
import com.realrec.mall.service.ExperimentMetricsService;
import com.realrec.mall.service.ModelVersion;
import com.realrec.mall.service.ProductService;
import com.realrec.mall.service.Recommendation;
import com.realrec.mall.service.RecommendationResult;
import com.realrec.mall.service.RecommendationService;
import com.realrec.mall.service.ServingConfigService;
import com.realrec.mall.service.UserInsightService;
import com.realrec.mall.service.UserService;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 团队分工演示：五个角色各对应一个可操作模块。
 */
@Controller
@RequestMapping("/team")
public class TeamController {

    private static final DateTimeFormatter TIME_LABEL = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final UserService userService;
    private final ProductService productService;
    private final BehaviorService behaviorService;
    private final RecommendationService recommendationService;
    private final UserInsightService insightService;
    private final ServingConfigService servingConfigService;
    private final ExperimentMetricsService experimentMetricsService;

    public TeamController(UserService userService, ProductService productService,
                          BehaviorService behaviorService, RecommendationService recommendationService,
                          UserInsightService insightService, ServingConfigService servingConfigService,
                          ExperimentMetricsService experimentMetricsService) {
        this.userService = userService;
        this.productService = productService;
        this.behaviorService = behaviorService;
        this.recommendationService = recommendationService;
        this.insightService = insightService;
        this.servingConfigService = servingConfigService;
        this.experimentMetricsService = experimentMetricsService;
    }

    @GetMapping
    public String hub(HttpSession session, Model model) {
        User me = userService.currentUser(session);
        Long uid = userId(me);
        String variant = servingConfigService.variant(session, uid);
        model.addAttribute("variant", variant);
        model.addAttribute("activeModel", servingConfigService.active());
        model.addAttribute("challenger", servingConfigService.challenger());
        model.addAttribute("servedModel", servingConfigService.modelForVariant(variant));
        model.addAttribute("behaviorCount", behaviorService.countAll(uid));
        model.addAttribute("active", "team");
        return "team";
    }

    @GetMapping("/features")
    public String features(HttpSession session, Model model) {
        User me = userService.currentUser(session);
        Long uid = userId(me);
        List<Behavior> mine = behaviorService.recent(uid, 1000);
        Map<Long, Product> products = productService.all().stream()
                .collect(Collectors.toMap(Product::getId, p -> p));

        long view = count(mine, BehaviorType.VIEW);
        long click = count(mine, BehaviorType.CLICK);
        long favorite = count(mine, BehaviorType.FAVORITE);
        long dislike = count(mine, BehaviorType.DISLIKE);
        long recentSeven = mine.stream()
                .filter(b -> b.getCreatedAt().isAfter(LocalDateTime.now().minusDays(7)))
                .count();
        String lastActive = mine.isEmpty()
                ? "暂无行为"
                : humanTime(Duration.between(mine.get(0).getCreatedAt(), LocalDateTime.now()).toMinutes());
        List<String> topTags = recommendationService.topTags(uid, 4);
        List<UserInsightService.CategoryStat> favoriteCategories = insightService.favoriteCategories(uid, 1);
        String topCategoryName = favoriteCategories.isEmpty() ? "暂无" : favoriteCategories.get(0).name();
        String topCategoryKey = favoriteCategories.isEmpty() ? "" : favoriteCategories.get(0).key();
        long topCategoryCount = favoriteCategories.isEmpty() ? 0 : favoriteCategories.get(0).count();

        RecommendationResult rec = recommendationService.recommend(uid, 1);
        Product sample = rec.getItems().isEmpty()
                ? productService.all().get(0)
                : rec.getItems().get(0).getProduct();
        Recommendation explain = recommendationService.explain(uid, sample);
        Set<String> tags = sample.getTags() == null || sample.getTags().isBlank()
                ? Set.of()
                : java.util.Arrays.stream(sample.getTags().split(","))
                .map(String::trim).filter(s -> !s.isEmpty()).collect(Collectors.toSet());
        long overlap = topTags.stream().filter(tags::contains).count();
        boolean categoryMatch = !topCategoryKey.isEmpty() && topCategoryKey.equals(sample.getCategoryKey());

        List<FeatureRow> rows = new ArrayList<>();
        rows.add(new FeatureRow("用户特征", "行为总量", String.valueOf(mine.size()), "浏览 / 点击 / 收藏 / 负反馈"));
        rows.add(new FeatureRow("用户特征", "近 7 天行为", recentSeven + " 次", "时间衰减统计窗口"));
        rows.add(new FeatureRow("用户特征", "行为分布",
                view + " / " + click + " / " + favorite + " / " + dislike,
                "浏览 / 点击 / 收藏 / 不感兴趣"));
        rows.add(new FeatureRow("用户特征", "偏好类目",
                topCategoryName.equals("暂无") ? "暂无" : topCategoryName + " · " + topCategoryCount + " 次",
                "按行为权重聚合"));
        rows.add(new FeatureRow("用户特征", "偏好标签",
                topTags.isEmpty() ? "暂无" : String.join(" / ", topTags), "最近行为加权衰减"));
        rows.add(new FeatureRow("用户特征", "最近活跃", lastActive, "行为发生时实时写入"));
        rows.add(new FeatureRow("物品特征", "样例商品", sample.getName(), "取当前 Top1 推荐"));
        rows.add(new FeatureRow("物品特征", "类目", sample.getCategory(), "类目键 " + sample.getCategoryKey()));
        rows.add(new FeatureRow("物品特征", "标签", tags.isEmpty() ? "无" : String.join(" / ", tags),
                tags.size() + " 个标签"));
        rows.add(new FeatureRow("物品特征", "价格 · 评分",
                "¥" + Math.round(sample.getPrice()) + " · ★" + sample.getRating(), "已售 " + sample.getSales()));
        rows.add(new FeatureRow("交叉特征", "类目匹配", categoryMatch ? "命中" : "未命中",
                "用户偏好类目 × 商品类目"));
        rows.add(new FeatureRow("交叉特征", "标签重合", overlap + " 个", "偏好标签与商品标签交集"));
        rows.add(new FeatureRow("交叉特征", "三路得分",
                "CF " + explain.getCfPercent() + "% · 内容 " + explain.getContentPercent()
                        + "% · 热度 " + explain.getHotPercent() + "%",
                "归一化后的召回得分"));
        rows.add(new FeatureRow("交叉特征", "预测匹配度", explain.getMatchPercent() + "%", "融合得分映射"));

        model.addAttribute("featureRows", rows);
        model.addAttribute("sample", sample);
        model.addAttribute("explain", explain);
        model.addAttribute("userLabel", me == null ? "演示用户" : me.getNickname());
        model.addAttribute("featureTime", LocalDateTime.now().format(TIME_LABEL));
        model.addAttribute("activeModel", servingConfigService.active());
        model.addAttribute("active", "team");
        return "team-features";
    }

    @GetMapping("/recall")
    public String recall(HttpSession session, Model model) {
        User me = userService.currentUser(session);
        Long uid = userId(me);
        String variant = servingConfigService.variant(session, uid);
        ModelVersion served = servingConfigService.modelForVariant(variant);
        RecommendationResult rec = recommendationService.recommend(uid, 60, 0,
                served.cf(), served.content(), served.hot());

        Map<String, List<Recommendation>> byChannel = rec.getItems().stream()
                .collect(Collectors.groupingBy(Recommendation::getChannel,
                        LinkedHashMap::new, Collectors.toList()));

        model.addAttribute("rec", rec);
        model.addAttribute("model", served);
        model.addAttribute("variant", variant);
        model.addAttribute("cfItems", top(byChannel.get("CF"), 5));
        model.addAttribute("contentItems", top(byChannel.get("CONTENT"), 5));
        model.addAttribute("hotItems", top(byChannel.get("HOT"), 5));
        model.addAttribute("finalTop", top(rec.getItems(), 10));
        model.addAttribute("active", "team");
        return "team-recall";
    }

    @GetMapping("/experiment")
    public String experiment(HttpSession session, Model model) {
        User me = userService.currentUser(session);
        Long uid = userId(me);
        String variant = servingConfigService.variant(session, uid);
        ModelVersion modelA = servingConfigService.active();
        ModelVersion modelB = servingConfigService.challenger();
        VariantStat statA = stat(modelA);
        VariantStat statB = stat(modelB);

        long samples = statA.exposures() + statB.exposures();
        String conclusion;
        if (samples < 10) {
            conclusion = "样本不足 10 次曝光，继续观察后再判断。";
        } else if (statB.ctr() > statA.ctr()) {
            conclusion = "B 组点击率领先 " + (statB.ctr() - statA.ctr()) + " 个百分点。";
        } else if (statA.ctr() > statB.ctr()) {
            conclusion = "A 组点击率领先 " + (statA.ctr() - statB.ctr()) + " 个百分点。";
        } else {
            conclusion = "两组点击率持平，建议继续扩大样本。";
        }

        model.addAttribute("variant", variant);
        model.addAttribute("modelA", modelA);
        model.addAttribute("modelB", modelB);
        model.addAttribute("statA", statA);
        model.addAttribute("statB", statB);
        model.addAttribute("bucketModel", "B".equals(variant) ? modelB : modelA);
        model.addAttribute("conclusion", conclusion);
        model.addAttribute("active", "team");
        return "team-experiment";
    }

    @PostMapping("/experiment/toggle")
    public String toggleExperiment(HttpSession session, RedirectAttributes redirectAttributes) {
        User me = userService.currentUser(session);
        String next = servingConfigService.toggleVariant(session, userId(me));
        redirectAttributes.addFlashAttribute("teamMessage", "已切换到 " + next + " 组，回到首页即可看到差异。");
        return "redirect:/team/experiment";
    }

    @GetMapping("/mobile")
    public String mobile(@RequestParam(defaultValue = "commute") String scene,
                         HttpSession session, Model model) {
        User me = userService.currentUser(session);
        Long uid = userId(me);
        Scene selected = scene(scene);
        RecommendationResult rec = recommendationService.recommend(uid, 6, 0,
                selected.cf(), selected.content(), selected.hot());
        List<MobileItem> items = rec.getItems().stream()
                .map(r -> new MobileItem(r, clickEstimate(r), dwellEstimate(r)))
                .toList();
        model.addAttribute("scene", selected);
        model.addAttribute("items", items);
        model.addAttribute("userLabel", me == null ? "演示用户" : me.getNickname());
        model.addAttribute("active", "team");
        return "team-mobile";
    }

    @GetMapping("/models")
    public String models(HttpSession session, Model model) {
        User me = userService.currentUser(session);
        Long uid = userId(me);
        List<ModelCard> cards = new ArrayList<>();
        ModelVersion active = servingConfigService.active();
        ModelVersion challenger = servingConfigService.challenger();
        for (ModelVersion version : servingConfigService.models()) {
            RecommendationResult rec = recommendationService.recommend(uid, 8, 0,
                    version.cf(), version.content(), version.hot());
            long categories = rec.getItems().stream()
                    .map(r -> r.getProduct().getCategoryKey()).distinct().count();
            int avgMatch = (int) Math.round(rec.getItems().stream()
                    .mapToInt(Recommendation::getMatchPercent).average().orElse(0));
            int avgScore = (int) Math.round(rec.getItems().stream()
                    .mapToDouble(Recommendation::getScore).average().orElse(0) * 100);
            String mix = "CF " + rec.getChannelCount("CF")
                    + " · 内容 " + rec.getChannelCount("CONTENT")
                    + " · 热度 " + rec.getChannelCount("HOT");
            cards.add(new ModelCard(version, categories, avgMatch, avgScore, mix,
                    rec.getLatencyMs(), version.key().equals(active.key()),
                    version.key().equals(challenger.key())));
        }
        model.addAttribute("cards", cards);
        model.addAttribute("activeModel", active);
        model.addAttribute("challenger", challenger);
        model.addAttribute("active", "team");
        return "team-models";
    }

    @PostMapping("/models/activate")
    public String activateModel(@RequestParam String key, HttpSession session,
                                RedirectAttributes redirectAttributes) {
        if (!userService.isLoggedIn(session)) {
            return "redirect:/login?next=/team/models";
        }
        boolean exists = servingConfigService.models().stream().anyMatch(m -> m.key().equals(key));
        if (!exists) {
            redirectAttributes.addFlashAttribute("teamMessage",
                    "模型不存在：" + key + "，线上模型保持不变。");
            return "redirect:/team/models";
        }
        servingConfigService.activate(key);
        session.setAttribute(ServingConfigService.SESSION_VARIANT, "A");
        redirectAttributes.addFlashAttribute("teamMessage",
                "已将 " + servingConfigService.byKey(key).name() + " 设为线上模型，并切到 A 组验证。");
        return "redirect:/team/models";
    }

    private VariantStat stat(ModelVersion version) {
        return new VariantStat(version.key(), version.name(),
                experimentMetricsService.exposures(version.key()),
                experimentMetricsService.clicks(version.key()),
                experimentMetricsService.ctr(version.key()));
    }

    private long count(List<Behavior> list, BehaviorType type) {
        return list.stream().filter(b -> b.getType() == type).count();
    }

    private List<Recommendation> top(List<Recommendation> list, int limit) {
        if (list == null) {
            return List.of();
        }
        return list.stream()
                .sorted(Comparator.comparingDouble(Recommendation::getScore).reversed())
                .limit(limit)
                .toList();
    }

    private int clickEstimate(Recommendation rec) {
        return Math.min(99, rec.getMatchPercent());
    }

    private int dwellEstimate(Recommendation rec) {
        int base = 52 + (int) Math.round(rec.getProduct().getRating() * 8);
        int boost = (int) Math.round(rec.getContentScore() * 8);
        return Math.min(99, base + boost);
    }

    private Scene scene(String key) {
        return switch (key == null ? "" : key) {
            case "lunch" -> new Scene("lunch", "午休放松", "兴趣优先", "有耐心慢慢挑，内容标签权重更高。",
                    0.45, 0.40, 0.15);
            case "night" -> new Scene("night", "夜间浏览", "发现热点", "时间更充裕，热度和新鲜感更有效。",
                    0.30, 0.30, 0.40);
            default -> new Scene("commute", "通勤路上", "快速决策", "停留时间短，内容相关与热度共同决定。",
                    0.30, 0.40, 0.30);
        };
    }

    private Long userId(User user) {
        return user == null ? 0L : user.getId();
    }

    private String humanTime(long minutes) {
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

    public record FeatureRow(String group, String name, String value, String note) {
    }

    public record VariantStat(String key, String name, long exposures, long clicks, int ctr) {
    }

    public record MobileItem(Recommendation rec, int clickEstimate, int dwellEstimate) {
    }

    public record ModelCard(ModelVersion version, long categories, int avgMatch, int avgScore,
                            String channelMix, long latencyMs, boolean online, boolean challenger) {
        public String getStatusLabel() {
            if (online) {
                return "在线";
            }
            if (challenger) {
                return "影子 · 实验组";
            }
            return "影子";
        }
    }

    public record Scene(String key, String name, String tag, String description,
                        double cf, double content, double hot) {
    }
}
