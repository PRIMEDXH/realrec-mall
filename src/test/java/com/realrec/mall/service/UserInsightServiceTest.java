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
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

/**
 * 用户洞察服务单元测试：重复浏览、类目偏好统计与偏好类目排序。
 */
@ExtendWith(MockitoExtension.class)
class UserInsightServiceTest {

    @Mock
    private BehaviorRepository behaviorRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private ProductService productService;

    @InjectMocks
    private UserInsightService service;

    private Product product(long id, String name, String key) {
        Product p = new Product();
        ReflectionTestUtils.setField(p, "id", id);
        p.setName(name);
        p.setCategoryKey(key);
        p.setCategory("咖啡茶饮");
        p.setTags("咖啡");
        return p;
    }

    @Test
    @DisplayName("I1 重复浏览：两次以上浏览/点击才统计，排除不感兴趣与收藏")
    void repeatViews() {
        LocalDateTime now = LocalDateTime.now();
        when(behaviorRepository.findByUserIdOrderByCreatedAtDesc(1L)).thenReturn(List.of(
                new Behavior(1L, 1L, BehaviorType.VIEW, "web", now.minusMinutes(30)),
                new Behavior(1L, 1L, BehaviorType.VIEW, "web", now.minusMinutes(10)),
                new Behavior(1L, 2L, BehaviorType.CLICK, "web", now.minusMinutes(20)),
                new Behavior(1L, 3L, BehaviorType.DISLIKE, "web", now.minusMinutes(5)),
                new Behavior(1L, 4L, BehaviorType.FAVORITE, "web", now.minusMinutes(5)),
                new Behavior(1L, 5L, BehaviorType.VIEW, "web", now.minusMinutes(5)),
                new Behavior(1L, 5L, BehaviorType.VIEW, "web", now.minusMinutes(4))));
        when(productRepository.findAll()).thenReturn(List.of(
                product(1L, "冷萃咖啡液", "coffee"),
                product(2L, "手冲滤纸", "coffee"),
                product(3L, "桌面托盘", "home"),
                product(4L, "马克杯", "coffee")));

        List<UserInsightService.RepeatView> result = service.repeatViews(1L, 5);

        assertEquals(1, result.size());
        assertEquals("冷萃咖啡液", result.get(0).product().getName());
        assertEquals(2, result.get(0).count());
        assertEquals("最近看过 2 次", result.get(0).getReason());
        assertEquals("10 分钟前", result.get(0).getLastLabel());
    }

    @Test
    @DisplayName("I2 重复浏览时间标签：刚刚、分钟、小时、天")
    void repeatViewLabels() {
        Product p = product(1L, "商品", "coffee");
        assertEquals("刚刚", new UserInsightService.RepeatView(p, 2, LocalDateTime.now()).getLastLabel());
        assertEquals("3 小时前", new UserInsightService.RepeatView(p, 2, LocalDateTime.now().minusHours(3)).getLastLabel());
        assertEquals("2 天前", new UserInsightService.RepeatView(p, 2, LocalDateTime.now().minusDays(2)).getLastLabel());
    }

    @Test
    @DisplayName("I3 类目统计：排除不感兴趣与缺失商品，按行为数排序并计算占比")
    void categoryStats() {
        LocalDateTime now = LocalDateTime.now();
        when(behaviorRepository.findByUserIdOrderByCreatedAtDesc(1L)).thenReturn(List.of(
                new Behavior(1L, 1L, BehaviorType.VIEW, "web", now.minusMinutes(10)),
                new Behavior(1L, 2L, BehaviorType.CLICK, "web", now.minusMinutes(20)),
                new Behavior(1L, 3L, BehaviorType.VIEW, "web", now.minusMinutes(5)),
                new Behavior(1L, 4L, BehaviorType.DISLIKE, "web", now.minusMinutes(5))));
        when(productRepository.findAll()).thenReturn(List.of(
                product(1L, "冷萃咖啡液", "coffee"),
                product(2L, "桌面托盘", "home"),
                product(4L, "马克杯", "coffee")));
        when(productService.categories()).thenReturn(List.of(
                new ProductService.Category("coffee", "咖啡茶饮", "#8A5A3B", 1),
                new ProductService.Category("home", "家居收纳", "#6E7B52", 1)));

        List<UserInsightService.CategoryStat> stats = service.categoryStats(1L);

        assertEquals(2, stats.size());
        assertEquals("coffee", stats.get(0).key());
        assertEquals(1L, stats.get(0).count());
        assertEquals(50, stats.get(0).sharePercent());
        assertEquals("home", stats.get(1).key());
        assertEquals(50, stats.get(1).sharePercent());
        assertEquals(0.7, stats.get(1).weight(), 0.05);
    }

    @Test
    @DisplayName("I4 偏好类目：过滤零行为类目并按权重降序截断")
    void favoriteCategories() {
        LocalDateTime now = LocalDateTime.now();
        when(behaviorRepository.findByUserIdOrderByCreatedAtDesc(1L)).thenReturn(List.of(
                new Behavior(1L, 1L, BehaviorType.VIEW, "web", now.minusMinutes(10)),
                new Behavior(1L, 2L, BehaviorType.CLICK, "web", now.minusMinutes(20))));
        when(productRepository.findAll()).thenReturn(List.of(
                product(1L, "冷萃咖啡液", "coffee"),
                product(2L, "桌面托盘", "home")));
        when(productService.categories()).thenReturn(List.of(
                new ProductService.Category("coffee", "咖啡茶饮", "#8A5A3B", 1),
                new ProductService.Category("home", "家居收纳", "#6E7B52", 1),
                new ProductService.Category("pet", "宠物生活", "#A8793F", 0)));

        List<UserInsightService.CategoryStat> favorites = service.favoriteCategories(1L, 1);

        assertEquals(1, favorites.size());
        assertEquals("home", favorites.get(0).key());
    }

    @Test
    @DisplayName("I5 无行为用户：类目统计全为 0，偏好类目为空")
    void emptyUser() {
        when(behaviorRepository.findByUserIdOrderByCreatedAtDesc(2L)).thenReturn(List.of());
        when(productRepository.findAll()).thenReturn(List.of());
        when(productService.categories()).thenReturn(List.of(
                new ProductService.Category("coffee", "咖啡茶饮", "#8A5A3B", 0)));

        assertTrue(service.repeatViews(2L, 4).isEmpty());
        assertEquals(0, service.categoryStats(2L).get(0).sharePercent());
        assertTrue(service.favoriteCategories(2L, 3).isEmpty());
    }
}
