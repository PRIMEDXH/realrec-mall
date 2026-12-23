package com.realrec.mall.web;

import com.realrec.mall.domain.Product;
import com.realrec.mall.domain.User;
import com.realrec.mall.service.BehaviorService;
import com.realrec.mall.service.ExperimentMetricsService;
import com.realrec.mall.service.ModelVersion;
import com.realrec.mall.service.ProductService;
import com.realrec.mall.service.RecommendationResult;
import com.realrec.mall.service.RecommendationService;
import com.realrec.mall.service.ServingConfigService;
import com.realrec.mall.service.UserInsightService;
import com.realrec.mall.service.UserService;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

@Controller
public class HomeController {

    private final UserService userService;
    private final ProductService productService;
    private final RecommendationService recommendationService;
    private final BehaviorService behaviorService;
    private final UserInsightService insightService;
    private final ServingConfigService servingConfigService;
    private final ExperimentMetricsService experimentMetricsService;

    public HomeController(UserService userService, ProductService productService,
                          RecommendationService recommendationService, BehaviorService behaviorService,
                          UserInsightService insightService, ServingConfigService servingConfigService,
                          ExperimentMetricsService experimentMetricsService) {
        this.userService = userService;
        this.productService = productService;
        this.recommendationService = recommendationService;
        this.behaviorService = behaviorService;
        this.insightService = insightService;
        this.servingConfigService = servingConfigService;
        this.experimentMetricsService = experimentMetricsService;
    }

    @GetMapping("/")
    public String home(@RequestParam(defaultValue = "0") int refresh,
                       HttpSession session, Model model) {
        User me = userService.currentUser(session);
        Long uid = me == null ? 0L : me.getId();
        String variant = servingConfigService.variant(session, uid);
        ModelVersion served = servingConfigService.modelForVariant(variant);
        session.setAttribute(ServingConfigService.SESSION_MODEL, served.key());
        experimentMetricsService.recordExposure(served.key());
        RecommendationResult rec = recommendationService.recommend(uid, 8, refresh,
                served.cf(), served.content(), served.hot());
        java.util.List<Product> hero = new java.util.ArrayList<>();
        java.util.Set<String> heroCategories = new java.util.HashSet<>();
        for (com.realrec.mall.service.Recommendation r : rec.getItems()) {
            if (heroCategories.add(r.getProduct().getCategoryKey())) {
                hero.add(r.getProduct());
            }
            if (hero.size() == 3) {
                break;
            }
        }
        List<Product> recent = recommendationService.recentlyViewed(uid, 4);
        model.addAttribute("rec", rec);
        model.addAttribute("hero", hero);
        model.addAttribute("repeatViews", insightService.repeatViews(uid, 4));
        model.addAttribute("hot", recommendationService.hotList(5));
        model.addAttribute("recent", recent);
        model.addAttribute("because", recommendationService.becauseYouViewed(uid, 4));
        model.addAttribute("topTags", recommendationService.topTags(uid, 5));
        model.addAttribute("productCount", productService.all().size());
        model.addAttribute("userCount", userService.userCount());
        model.addAttribute("behaviorCount", behaviorService.countAll(uid));
        model.addAttribute("refresh", refresh);
        model.addAttribute("servedModel", served);
        model.addAttribute("abVariant", variant);
        model.addAttribute("active", "home");
        return "home";
    }
}
