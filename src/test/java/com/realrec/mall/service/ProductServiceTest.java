package com.realrec.mall.service;

import com.realrec.mall.domain.Product;
import com.realrec.mall.repo.ProductRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

/**
 * 商品服务单元测试：分类统计、条件筛选与四种排序。
 */
@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock
    private ProductRepository productRepository;

    @InjectMocks
    private ProductService productService;

    private Product product(long id, String name, String key, String category, String tags,
                            double price, double rating, int sales) {
        Product p = new Product();
        ReflectionTestUtils.setField(p, "id", id);
        p.setName(name);
        p.setCategoryKey(key);
        p.setCategory(category);
        p.setTags(tags);
        p.setPrice(price);
        p.setOriginalPrice(price + 10);
        p.setRating(rating);
        p.setSales(sales);
        return p;
    }

    private List<Product> sample() {
        return List.of(
                product(1, "冷萃咖啡液 6 瓶装", "coffee", "咖啡茶饮", "冷萃,低酸", 79, 4.8, 100),
                product(2, "手冲滤纸 100 张", "coffee", "咖啡茶饮", "手冲,耗材", 19, 4.5, 50),
                product(3, "桌面收纳托盘", "home", "家居收纳", "收纳,桌面", 39, 4.6, 80));
    }

    @Test
    @DisplayName("P1 全量、按 id 查询与分类统计")
    void allFindAndCategories() {
        when(productRepository.findAll()).thenReturn(sample());
        when(productRepository.findById(1L)).thenReturn(java.util.Optional.of(sample().get(0)));
        when(productRepository.findById(99L)).thenReturn(java.util.Optional.empty());

        assertEquals(3, productService.all().size());
        assertEquals("冷萃咖啡液 6 瓶装", productService.find(1L).getName());
        assertNull(productService.find(99L));

        List<ProductService.Category> categories = productService.categories();
        assertEquals(8, categories.size());
        assertEquals("咖啡茶饮", categories.get(1).name());
        assertEquals(2L, categories.get(1).count());
        assertEquals(1L, categories.get(3).count());
        assertEquals(0L, categories.get(0).count());
    }

    @Test
    @DisplayName("P2 条件筛选与排序：销量、价格升降、评分")
    void queryFiltersAndSorts() {
        when(productRepository.findAll()).thenReturn(sample());

        assertEquals(List.of(1L, 3L, 2L), ids(productService.query(null, null, null)));
        assertEquals(List.of(2L, 1L), ids(productService.query("coffee", null, "price-asc")));
        assertEquals(List.of(1L, 2L), ids(productService.query("coffee", null, "price-desc")));
        assertEquals(List.of(1L, 2L), ids(productService.query("", "咖啡", "sales")));
        assertEquals(List.of(3L), ids(productService.query("", "收纳", "rating")));
        assertEquals(List.of(3L), ids(productService.query("", "家居", "sales")));
        assertTrue(productService.query("pet", null, "sales").isEmpty());
    }

    private List<Long> ids(List<Product> list) {
        return list.stream().map(Product::getId).toList();
    }

    @Test
    @DisplayName("P3 分类名称与颜色：命中与缺省")
    void categoryNameAndColor() {
        assertEquals("咖啡茶饮", productService.categoryName("coffee"));
        assertEquals("#8A5A3B", productService.categoryColor("coffee"));
        assertEquals("全部商品", productService.categoryName("unknown"));
        assertEquals("#315C6B", productService.categoryColor("unknown"));
    }

    @Test
    @DisplayName("P4 标签解析：空值与逗号分隔")
    void tagListParsing() {
        Product blank = product(9, "无标签", "home", "家居收纳", "  ", 10, 4.0, 1);
        Product normal = product(10, "双标签", "home", "家居收纳", "收纳, 桌面", 10, 4.0, 1);

        assertTrue(blank.getTagList().isEmpty());
        assertEquals(List.of("收纳", "桌面"), normal.getTagList());
    }
}
