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
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 行为服务单元测试：写入规则、收藏切换与查询。
 */
@ExtendWith(MockitoExtension.class)
class BehaviorServiceTest {

    @Mock
    private BehaviorRepository behaviorRepository;

    @Mock
    private ProductRepository productRepository;

    @InjectMocks
    private BehaviorService behaviorService;

    private Product product(long id, String name) {
        Product p = new Product();
        ReflectionTestUtils.setField(p, "id", id);
        p.setName(name);
        p.setCategoryKey("coffee");
        p.setCategory("咖啡茶饮");
        p.setTags("咖啡");
        return p;
    }

    @Test
    @DisplayName("B1 写入不感兴趣时清理同商品收藏")
    void dislikeRemovesFavorite() {
        Behavior favorite = new Behavior(1L, 2L, BehaviorType.FAVORITE, "web", LocalDateTime.now());
        when(behaviorRepository.findFirstByUserIdAndProductIdAndType(1L, 2L, BehaviorType.FAVORITE))
                .thenReturn(Optional.of(favorite));
        when(behaviorRepository.save(any(Behavior.class))).thenAnswer(inv -> inv.getArgument(0));

        Behavior saved = behaviorService.record(1L, 2L, BehaviorType.DISLIKE, "detail");

        assertEquals(BehaviorType.DISLIKE, saved.getType());
        assertEquals("detail", saved.getSource());
        verify(behaviorRepository).delete(favorite);
    }

    @Test
    @DisplayName("B2 写入收藏时清理同商品不感兴趣，来源缺省为 web")
    void favoriteRemovesDislikeAndDefaultsSource() {
        Behavior dislike = new Behavior(1L, 2L, BehaviorType.DISLIKE, "web", LocalDateTime.now());
        when(behaviorRepository.findFirstByUserIdAndProductIdAndType(1L, 2L, BehaviorType.DISLIKE))
                .thenReturn(Optional.of(dislike));
        when(behaviorRepository.save(any(Behavior.class))).thenAnswer(inv -> inv.getArgument(0));

        Behavior saved = behaviorService.record(1L, 2L, BehaviorType.FAVORITE, "  ");

        assertEquals("web", saved.getSource());
        verify(behaviorRepository).delete(dislike);
    }

    @Test
    @DisplayName("B3 普通行为直接落库，不触发收藏/不感兴趣清理")
    void viewRecordHasNoSideEffect() {
        when(behaviorRepository.save(any(Behavior.class))).thenAnswer(inv -> inv.getArgument(0));

        Behavior saved = behaviorService.record(1L, 3L, BehaviorType.VIEW, null);

        assertEquals(BehaviorType.VIEW, saved.getType());
        assertEquals("web", saved.getSource());
        verify(behaviorRepository, never()).delete(any(Behavior.class));
    }

    @Test
    @DisplayName("B4 收藏切换：已收藏则取消，未收藏则新增并清理不感兴趣")
    void toggleFavoriteBranches() {
        Behavior favorite = new Behavior(1L, 2L, BehaviorType.FAVORITE, "web", LocalDateTime.now());
        when(behaviorRepository.findFirstByUserIdAndProductIdAndType(1L, 2L, BehaviorType.FAVORITE))
                .thenReturn(Optional.of(favorite));
        assertFalse(behaviorService.toggleFavorite(1L, 2L));
        verify(behaviorRepository).delete(favorite);

        Behavior dislike = new Behavior(1L, 5L, BehaviorType.DISLIKE, "web", LocalDateTime.now());
        when(behaviorRepository.findFirstByUserIdAndProductIdAndType(1L, 5L, BehaviorType.FAVORITE))
                .thenReturn(Optional.empty());
        when(behaviorRepository.findFirstByUserIdAndProductIdAndType(1L, 5L, BehaviorType.DISLIKE))
                .thenReturn(Optional.of(dislike));
        assertTrue(behaviorService.toggleFavorite(1L, 5L));
        verify(behaviorRepository).delete(dislike);
        verify(behaviorRepository).save(any(Behavior.class));
    }

    @Test
    @DisplayName("B5 收藏查询：布尔判断、ID 集合与商品去重")
    void favoriteQueries() {
        Behavior b1 = new Behavior(1L, 10L, BehaviorType.FAVORITE, "web", LocalDateTime.now());
        Behavior b2 = new Behavior(1L, 10L, BehaviorType.FAVORITE, "web", LocalDateTime.now());
        Behavior b3 = new Behavior(1L, 20L, BehaviorType.FAVORITE, "web", LocalDateTime.now());
        Behavior b4 = new Behavior(1L, 99L, BehaviorType.FAVORITE, "web", LocalDateTime.now());
        when(behaviorRepository.findFirstByUserIdAndProductIdAndType(1L, 10L, BehaviorType.FAVORITE))
                .thenReturn(Optional.of(b1));
        when(behaviorRepository.findFirstByUserIdAndProductIdAndType(1L, 11L, BehaviorType.FAVORITE))
                .thenReturn(Optional.empty());
        when(behaviorRepository.findByUserIdAndTypeOrderByCreatedAtDesc(1L, BehaviorType.FAVORITE))
                .thenReturn(List.of(b1, b2, b3, b4));
        when(productRepository.findAll()).thenReturn(List.of(product(10L, "咖啡"), product(20L, "杯子")));

        assertTrue(behaviorService.isFavorite(1L, 10L));
        assertFalse(behaviorService.isFavorite(1L, 11L));
        assertEquals(Set.of(10L, 20L, 99L), behaviorService.favoriteIds(1L));
        List<Product> favorites = behaviorService.favoriteProducts(1L);
        assertEquals(2, favorites.size());
        assertEquals("咖啡", favorites.get(0).getName());
        assertEquals("杯子", favorites.get(1).getName());
    }

    @Test
    @DisplayName("B6 统计与最近行为：按类型计数、总量与条数截断")
    void countsAndRecent() {
        when(behaviorRepository.countByUserId(1L)).thenReturn(9L);
        when(behaviorRepository.countByUserIdAndType(1L, BehaviorType.FAVORITE)).thenReturn(2L);
        when(behaviorRepository.findByUserIdOrderByCreatedAtDesc(1L)).thenReturn(List.of(
                new Behavior(1L, 1L, BehaviorType.VIEW, "web", LocalDateTime.now()),
                new Behavior(1L, 2L, BehaviorType.CLICK, "web", LocalDateTime.now()),
                new Behavior(1L, 3L, BehaviorType.VIEW, "web", LocalDateTime.now())));

        assertEquals(9L, behaviorService.countAll(1L));
        assertEquals(2L, behaviorService.countByType(1L, BehaviorType.FAVORITE));
        assertEquals(2, behaviorService.recent(1L, 2).size());
        verify(behaviorRepository, never()).findByUserIdAndTypeOrderByCreatedAtDesc(eq(1L), eq(BehaviorType.DISLIKE));
    }
}
