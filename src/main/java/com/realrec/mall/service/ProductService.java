package com.realrec.mall.service;

import com.realrec.mall.domain.Product;
import com.realrec.mall.repo.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
public class ProductService {

    public record Category(String key, String name, String color, long count) {
    }

    private static final String[][] CATEGORY_DEFS = {
            {"commute", "通勤出行", "#315C6B"},
            {"coffee", "咖啡茶饮", "#8A5A3B"},
            {"kitchen", "厨房小电", "#B45A3C"},
            {"home", "家居收纳", "#6E7B52"},
            {"sport", "运动户外", "#3F6B4F"},
            {"digital", "数码办公", "#42506B"},
            {"care", "个护清洁", "#7A5B6E"},
            {"pet", "宠物生活", "#A8793F"}
    };

    private final ProductRepository productRepository;

    /** 商品目录在运行期只读（仅启动时由 DataSeeder 写入），首次读取后缓存在内存。 */
    private volatile List<Product> catalog;

    public ProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    private List<Product> catalog() {
        List<Product> current = catalog;
        if (current == null) {
            current = List.copyOf(productRepository.findAll());
            catalog = current;
        }
        return current;
    }

    @Transactional(readOnly = true)
    public List<Product> all() {
        return catalog();
    }

    @Transactional(readOnly = true)
    public Product find(Long id) {
        return productRepository.findById(id).orElse(null);
    }

    @Transactional(readOnly = true)
    public List<Category> categories() {
        List<Product> all = catalog();
        List<Category> result = new ArrayList<>();
        for (String[] def : CATEGORY_DEFS) {
            long count = all.stream().filter(p -> p.getCategoryKey().equals(def[0])).count();
            result.add(new Category(def[0], def[1], def[2], count));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public List<Product> query(String category, String q, String sort) {
        String key = category == null ? "" : category.trim();
        String keyword = q == null ? "" : q.trim().toLowerCase();
        List<Product> list = catalog().stream()
                .filter(p -> key.isEmpty() || p.getCategoryKey().equals(key))
                .filter(p -> keyword.isEmpty()
                        || p.getName().toLowerCase().contains(keyword)
                        || p.getTags().toLowerCase().contains(keyword)
                        || p.getCategory().toLowerCase().contains(keyword))
                .collect(java.util.stream.Collectors.toCollection(ArrayList::new));

        Comparator<Product> comparator = switch (sort == null ? "sales" : sort) {
            case "price-asc" -> Comparator.comparingDouble(Product::getPrice);
            case "price-desc" -> Comparator.comparingDouble(Product::getPrice).reversed();
            case "rating" -> Comparator.comparingDouble(Product::getRating).reversed();
            default -> Comparator.comparingInt(Product::getSales).reversed();
        };
        list.sort(comparator);
        return list;
    }

    @Transactional(readOnly = true)
    public String categoryName(String key) {
        for (String[] def : CATEGORY_DEFS) {
            if (def[0].equals(key)) {
                return def[1];
            }
        }
        return "全部商品";
    }

    @Transactional(readOnly = true)
    public String categoryColor(String key) {
        for (String[] def : CATEGORY_DEFS) {
            if (def[0].equals(key)) {
                return def[2];
            }
        }
        return "#315C6B";
    }
}
