package com.realrec.mall.web;

import com.realrec.mall.domain.BehaviorType;
import com.realrec.mall.domain.Product;
import com.realrec.mall.domain.User;
import com.realrec.mall.service.BehaviorService;
import com.realrec.mall.service.ModelVersion;
import com.realrec.mall.service.ProductService;
import com.realrec.mall.service.Recommendation;
import com.realrec.mall.service.RecommendationService;
import com.realrec.mall.service.ServingConfigService;
import com.realrec.mall.service.UserInsightService;
import com.realrec.mall.service.UserService;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Controller
public class ProductController {

    private final ProductService productService;
    private final RecommendationService recommendationService;
    private final BehaviorService behaviorService;
    private final UserService userService;
    private final UserInsightService insightService;
    private final ServingConfigService servingConfigService;

    public ProductController(ProductService productService, RecommendationService recommendationService,
                             BehaviorService behaviorService, UserService userService,
                             UserInsightService insightService, ServingConfigService servingConfigService) {
        this.productService = productService;
        this.recommendationService = recommendationService;
        this.behaviorService = behaviorService;
        this.userService = userService;
        this.insightService = insightService;
        this.servingConfigService = servingConfigService;
    }

    @GetMapping("/products")
    public String products(@RequestParam(required = false) String category,
                           @RequestParam(required = false) String q,
                           @RequestParam(defaultValue = "recommend") String sort,
                           HttpSession session, Model model) {
        User me = userService.currentUser(session);
        Long uid = me == null ? 0L : me.getId();
        String key = category == null ? "" : category.trim();
        String keyword = q == null ? "" : q.trim();

        List<Product> list;
        if ("recommend".equals(sort)) {
            List<Product> ordered = recommendationService.recommend(uid, 60).getItems().stream()
                    .map(Recommendation::getProduct).collect(Collectors.toCollection(ArrayList::new));
            Set<Long> seen = new HashSet<>();
            ordered.forEach(p -> seen.add(p.getId()));
            productService.all().stream()
                    .filter(p -> !seen.contains(p.getId()))
                    .sorted((a, b) -> Integer.compare(b.getSales(), a.getSales()))
                    .forEach(ordered::add);
            list = ordered.stream()
                    .filter(p -> key.isEmpty() || p.getCategoryKey().equals(key))
                    .filter(p -> keyword.isEmpty()
                            || p.getName().toLowerCase().contains(keyword.toLowerCase())
                            || p.getTags().toLowerCase().contains(keyword.toLowerCase()))
                    .toList();
        } else {
            list = productService.query(key, keyword, sort);
        }

        model.addAttribute("products", list);
        model.addAttribute("category", key);
        model.addAttribute("categoryName", key.isEmpty() ? "全部商品" : productService.categoryName(key));
        model.addAttribute("q", keyword);
        model.addAttribute("sort", sort);
        model.addAttribute("resultCount", list.size());
        model.addAttribute("active", "products");
        return "products";
    }

    @GetMapping("/product/{id}")
    public String detail(@PathVariable Long id, HttpSession session, Model model) {
        Product product = productService.find(id);
        if (product == null) {
            return "redirect:/products";
        }
        User me = userService.currentUser(session);
        Long uid = me == null ? 0L : me.getId();
        Recommendation explain = recommendationService.explain(uid, product);
        List<Product> recent = recommendationService.recentlyViewed(uid, 4);
        model.addAttribute("product", product);
        model.addAttribute("explain", explain);
        model.addAttribute("similar", recommendationService.similar(product, 4));
        model.addAttribute("because", recommendationService.becauseYouViewed(uid, 4));
        model.addAttribute("recent", recent);
        model.addAttribute("topTags", recommendationService.topTags(uid, 5));
        model.addAttribute("favorite", behaviorService.isFavorite(uid, id));
        model.addAttribute("active", "products");
        return "product";
    }

    @GetMapping("/favorites")
    public String favorites(HttpSession session, Model model) {
        User me = userService.currentUser(session);
        Long uid = me == null ? 0L : me.getId();
        model.addAttribute("items", behaviorService.favoriteProducts(uid));
        model.addAttribute("active", "favorites");
        return "favorites";
    }

    @GetMapping("/me")
    public String me(HttpSession session, Model model) {
        User me = userService.currentUser(session);
        Long uid = me == null ? 0L : me.getId();
        List<HistoryItem> history = behaviorService.recent(uid, 14).stream()
                .map(b -> {
                    Product p = productService.find(b.getProductId());
                    if (p == null) {
                        return null;
                    }
                    String tone = switch (b.getType()) {
                        case VIEW -> "view";
                        case CLICK -> "click";
                        case FAVORITE -> "favorite";
                        case DISLIKE -> "dislike";
                    };
                    return new HistoryItem(p, b.getType().getLabel(), tone,
                            RelativeTime.format(b.getCreatedAt()));
                })
                .filter(java.util.Objects::nonNull)
                .toList();
        model.addAttribute("history", history);
        model.addAttribute("stats", Map.of(
                "all", behaviorService.countAll(uid),
                "favorite", behaviorService.countByType(uid, BehaviorType.FAVORITE),
                "dislike", behaviorService.countByType(uid, BehaviorType.DISLIKE)
        ));
        model.addAttribute("topTags", recommendationService.topTags(uid, 6));
        model.addAttribute("categoryStats", insightService.categoryStats(uid));
        model.addAttribute("favoriteCategories", insightService.favoriteCategories(uid, 3));
        model.addAttribute("rec", recommendationService.recommend(uid, 8));
        model.addAttribute("favorites", behaviorService.favoriteProducts(uid).stream().limit(4).toList());
        model.addAttribute("active", "me");
        return "me";
    }

    @GetMapping("/algorithm")
    public String algorithm(HttpSession session, Model model) {
        User me = userService.currentUser(session);
        Long uid = me == null ? 0L : me.getId();
        model.addAttribute("rec", recommendationService.recommend(uid, 8));
        model.addAttribute("topTags", recommendationService.topTags(uid, 6));
        model.addAttribute("hot", recommendationService.hotList(6));
        ModelVersion version = servingConfigService.active();
        model.addAttribute("model", version);
        model.addAttribute("weights", Map.of(
                "cf", version.cf(),
                "content", version.content(),
                "hot", version.hot()
        ));
        model.addAttribute("active", "algorithm");
        return "algorithm";
    }

    public record HistoryItem(Product product, String action, String tone, String time) {
    }

    static class RelativeTime {
        static String format(java.time.LocalDateTime time) {
            long minutes = java.time.Duration.between(time, java.time.LocalDateTime.now()).toMinutes();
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
            long days = hours / 24;
            if (days < 30) {
                return days + " 天前";
            }
            return time.toLocalDate().toString();
        }
    }
}
