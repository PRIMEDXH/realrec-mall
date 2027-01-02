package com.realrec.mall.web;

import com.realrec.mall.domain.BehaviorType;
import com.realrec.mall.domain.Product;
import com.realrec.mall.domain.User;
import com.realrec.mall.service.BehaviorService;
import com.realrec.mall.service.ExperimentMetricsService;
import com.realrec.mall.service.ProductService;
import com.realrec.mall.service.RecommendationResult;
import com.realrec.mall.service.RecommendationService;
import com.realrec.mall.service.ServingConfigService;
import com.realrec.mall.service.UserService;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class ApiController {

    private final UserService userService;
    private final ProductService productService;
    private final BehaviorService behaviorService;
    private final RecommendationService recommendationService;
    private final ExperimentMetricsService experimentMetricsService;

    public ApiController(UserService userService, ProductService productService,
                         BehaviorService behaviorService, RecommendationService recommendationService,
                         ExperimentMetricsService experimentMetricsService) {
        this.userService = userService;
        this.productService = productService;
        this.behaviorService = behaviorService;
        this.recommendationService = recommendationService;
        this.experimentMetricsService = experimentMetricsService;
    }

    public record BehaviorRequest(Long productId, String type, String source) {
    }

    @PostMapping("/behaviors")
    public ResponseEntity<?> record(@RequestBody BehaviorRequest body, HttpSession session) {
        if (body == null || body.productId() == null || body.type() == null) {
            return ResponseEntity.badRequest().body(Map.of("ok", false, "message", "缺少商品或行为类型"));
        }
        Product product = productService.find(body.productId());
        if (product == null) {
            return ResponseEntity.badRequest().body(Map.of("ok", false, "message", "商品不存在"));
        }
        BehaviorType type;
        try {
            type = BehaviorType.valueOf(body.type().trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("ok", false, "message", "未知行为类型"));
        }
        User me = userService.currentUser(session);
        if (me == null || !userService.isLoggedIn(session)) {
            return ResponseEntity.status(401).body(Map.of("ok", false, "message", "请先登录"));
        }
        boolean favorite;
        if (type == BehaviorType.FAVORITE) {
            favorite = behaviorService.toggleFavorite(me.getId(), product.getId());
        } else {
            behaviorService.record(me.getId(), product.getId(), type, body.source());
            favorite = behaviorService.isFavorite(me.getId(), product.getId());
        }
        if (type == BehaviorType.CLICK) {
            Object served = session.getAttribute(ServingConfigService.SESSION_MODEL);
            if (served instanceof String modelKey) {
                experimentMetricsService.recordClick(modelKey);
            }
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("ok", true);
        result.put("favorite", favorite);
        result.put("type", type.name());
        result.put("label", type.getLabel());
        result.put("guest", false);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/recommendations")
    public RecommendationResult recommendations(@RequestParam(defaultValue = "8") int limit,
                                                @RequestParam(defaultValue = "0") int refresh,
                                                HttpSession session) {
        User me = userService.currentUser(session);
        Long uid = me == null ? 0L : me.getId();
        int safeLimit = Math.max(1, Math.min(limit, 24));
        return recommendationService.recommend(uid, safeLimit, Math.max(0, refresh));
    }
}
