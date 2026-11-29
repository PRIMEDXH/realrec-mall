package com.realrec.mall.service;

import com.realrec.mall.domain.Behavior;
import com.realrec.mall.domain.Product;
import com.realrec.mall.domain.User;
import com.realrec.mall.repo.BehaviorRepository;
import com.realrec.mall.repo.ProductRepository;
import com.realrec.mall.repo.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
class RecommendationServiceTest {

    @Autowired
    private RecommendationService recommendationService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private BehaviorRepository behaviorRepository;

    private Long demoUserId() {
        return userRepository.findByUsername("demo").orElseThrow().getId();
    }

    @Test
    void coldStartUserGetsHotFallback() {
        User user = userRepository.save(new User(
                "cold_" + System.nanoTime(), "x", "冷启动用户", "#315C6B", "test", LocalDateTime.now()));
        RecommendationResult result = recommendationService.recommend(user.getId(), 8);

        assertTrue(result.isColdStart(), "无行为用户应标记为冷启动");
        assertFalse(result.getItems().isEmpty(), "冷启动也应返回热门兜底");
        assertTrue(result.getItems().stream()
                        .allMatch(r -> "HOT".equals(r.getChannel()) || "COLD".equals(r.getChannel())),
                "冷启动只能走热度通道");
    }

    @Test
    void recommendsItemsOutsideUserHistory() {
        Long uid = demoUserId();
        Set<Long> seen = behaviorRepository.findByUserIdOrderByCreatedAtDesc(uid).stream()
                .map(Behavior::getProductId)
                .collect(Collectors.toSet());

        RecommendationResult result = recommendationService.recommend(uid, 8);

        assertFalse(result.getItems().isEmpty(), "演示用户应有个性化结果");
        assertTrue(result.getItems().stream()
                        .noneMatch(r -> seen.contains(r.getProduct().getId())),
                "已交互商品不应重复推荐");
    }

    @Test
    void resultKeepsChannelAndReason() {
        Long uid = demoUserId();
        Set<Long> seen = behaviorRepository.findByUserIdOrderByCreatedAtDesc(uid).stream()
                .map(Behavior::getProductId)
                .collect(Collectors.toSet());
        Product product = productRepository.findAll().stream()
                .filter(p -> !seen.contains(p.getId()))
                .findFirst()
                .orElseThrow();

        Recommendation recommendation = recommendationService.explain(uid, product);

        assertNotNull(recommendation.getReason(), "推荐理由不能为空");
        assertFalse(recommendation.getReason().isBlank(), "推荐理由不能为空字符串");
        assertTrue(recommendation.getMatchPercent() >= 58 && recommendation.getMatchPercent() <= 99,
                "匹配度应落在 58-99 区间");
    }

    @Test
    void diversityCapsSingleCategory() {
        List<Recommendation> items = recommendationService.recommend(demoUserId(), 8).getItems();
        long categories = items.stream()
                .map(r -> r.getProduct().getCategoryKey())
                .distinct()
                .count();

        assertTrue(categories >= 3, "8 件推荐至少覆盖 3 个类目");
        assertTrue(items.stream()
                        .collect(Collectors.groupingBy(r -> r.getProduct().getCategoryKey(), Collectors.counting()))
                        .values().stream().allMatch(count -> count <= 3),
                "单类目数量应受多样性控制");
    }

    @Test
    void hotListIsSortedByScore() {
        List<Recommendation> hot = recommendationService.hotList(6);

        assertFalse(hot.isEmpty(), "热门列表不应为空");
        for (int i = 1; i < hot.size(); i++) {
            assertTrue(hot.get(i - 1).getScore() >= hot.get(i).getScore(),
                    "热门列表应按得分降序");
        }
    }

    @Test
    void topTagsRespectsLimit() {
        List<String> tags = recommendationService.topTags(demoUserId(), 3);

        assertTrue(tags.size() <= 3, "偏好标签数量不能超过限制");
        assertEquals(tags.stream().distinct().count(), tags.size(), "偏好标签不应重复");
    }
}
