package com.realrec.mall.service;

import com.realrec.mall.domain.Behavior;
import com.realrec.mall.domain.BehaviorType;
import com.realrec.mall.domain.Product;
import com.realrec.mall.repo.BehaviorRepository;
import com.realrec.mall.repo.ProductRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 协作者隔离测试：用 Mockito 打桩两个 Repository，验证推荐服务的通道与排序行为。
 * 同时验证优化后的取数路径：近 7 天窗口 + 相似用户预筛，不再全量加载行为表。
 */
@ExtendWith(MockitoExtension.class)
class RecommendationServiceMockitoTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private BehaviorRepository behaviorRepository;

    @InjectMocks
    private RecommendationService recommendationService;

    private Product product(long id, String name, String key) {
        Product p = new Product();
        ReflectionTestUtils.setField(p, "id", id);
        p.setName(name);
        p.setCategoryKey(key);
        p.setCategory(key);
        p.setTags("测试");
        p.setPrice(10);
        return p;
    }

    @Test
    @DisplayName("S1 无行为用户走热门兜底，返回 COLD 通道")
    void coldStartUsesHotChannel() {
        List<Product> products = List.of(product(1, "商品A", "coffee"), product(2, "商品B", "home"));
        when(productRepository.findAll()).thenReturn(products);
        when(behaviorRepository.findByUserIdOrderByCreatedAtDesc(99L)).thenReturn(List.of());
        when(behaviorRepository.findByCreatedAtAfterOrderByCreatedAtDesc(any())).thenReturn(List.of());

        RecommendationResult result = recommendationService.recommend(99L, 2);

        assertTrue(result.isColdStart());
        assertEquals(2, result.getItems().size());
        assertTrue(result.getItems().stream().allMatch(r -> "COLD".equals(r.getChannel())));
    }

    @Test
    @DisplayName("S2 推荐与解释走窗口查询和相似用户预筛，不再 findAll 行为表")
    void recommendUsesWindowQuery() {
        List<Product> products = List.of(product(1, "商品A", "coffee"), product(2, "商品B", "home"));
        Behavior b = new Behavior(7L, 2L, BehaviorType.CLICK, "home", LocalDateTime.now().minusHours(1));
        when(productRepository.findAll()).thenReturn(products);
        when(behaviorRepository.findByUserIdOrderByCreatedAtDesc(7L)).thenReturn(List.of(b));
        when(behaviorRepository.findByCreatedAtAfterOrderByCreatedAtDesc(any())).thenReturn(List.of(b));
        when(behaviorRepository.findSimilarUserIds(anyLong(), anyCollection(), any(), anyLong()))
                .thenReturn(List.of());

        recommendationService.recommend(7L, 2);
        recommendationService.explain(7L, products.get(0));

        verify(behaviorRepository, times(2)).findByCreatedAtAfterOrderByCreatedAtDesc(any());
        verify(behaviorRepository, times(0)).findAll();
    }

    @Test
    @DisplayName("S3 已交互商品不重复推荐")
    void interactedProductExcluded() {
        List<Product> products = List.of(product(1, "商品A", "coffee"), product(2, "商品B", "home"));
        Behavior mine = new Behavior(5L, 1L, BehaviorType.FAVORITE, "detail", LocalDateTime.now());
        Behavior other = new Behavior(6L, 2L, BehaviorType.CLICK, "home", LocalDateTime.now());
        when(productRepository.findAll()).thenReturn(products);
        when(behaviorRepository.findByUserIdOrderByCreatedAtDesc(5L)).thenReturn(List.of(mine));
        when(behaviorRepository.findByCreatedAtAfterOrderByCreatedAtDesc(any())).thenReturn(List.of(mine, other));
        when(behaviorRepository.findSimilarUserIds(anyLong(), anyCollection(), any(), eq(2L))).thenReturn(List.of());
        when(behaviorRepository.findSimilarUserIds(anyLong(), anyCollection(), any(), eq(1L))).thenReturn(List.of(6L));
        when(behaviorRepository.findByUserIdInAndCreatedAtAfter(anyCollection(), any())).thenReturn(List.of(other));

        RecommendationResult result = recommendationService.recommend(5L, 2);

        assertFalse(result.getItems().stream().anyMatch(r -> r.getProduct().getId().equals(1L)),
                "已收藏商品不应再次推荐");
    }
}
