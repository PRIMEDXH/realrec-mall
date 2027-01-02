package com.realrec.mall.service;

import com.realrec.mall.domain.Behavior;
import com.realrec.mall.domain.BehaviorType;
import com.realrec.mall.domain.Product;
import com.realrec.mall.repo.BehaviorRepository;
import com.realrec.mall.repo.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class BehaviorService {

    private final BehaviorRepository behaviorRepository;
    private final ProductRepository productRepository;

    public BehaviorService(BehaviorRepository behaviorRepository, ProductRepository productRepository) {
        this.behaviorRepository = behaviorRepository;
        this.productRepository = productRepository;
    }

    @Transactional
    public Behavior record(Long userId, Long productId, BehaviorType type, String source) {
        if (type == BehaviorType.DISLIKE) {
            behaviorRepository.findFirstByUserIdAndProductIdAndType(userId, productId, BehaviorType.FAVORITE)
                    .ifPresent(behaviorRepository::delete);
        }
        if (type == BehaviorType.FAVORITE) {
            behaviorRepository.findFirstByUserIdAndProductIdAndType(userId, productId, BehaviorType.DISLIKE)
                    .ifPresent(behaviorRepository::delete);
        }
        Behavior behavior = new Behavior(userId, productId, type, normalizeSource(source), LocalDateTime.now());
        return behaviorRepository.save(behavior);
    }

    /**
     * 来源字段落库长度为 24，超长输入截断，避免数据库约束异常直接冒成 500。
     */
    static String normalizeSource(String source) {
        String value = source == null ? "" : source.trim();
        if (value.isEmpty()) {
            return "web";
        }
        return value.length() > 24 ? value.substring(0, 24) : value;
    }

    /**
     * 收藏切换：并发请求下先查后写会产生重复 FAVORITE 行（实验五 C4 复现），
     * 单实例下用 synchronized 串行化，且不加方法级事务，保证每次仓库调用提交后再释放锁。
     * 多实例部署仍需数据库唯一约束或悲观锁兜底。
     */
    public synchronized boolean toggleFavorite(Long userId, Long productId) {
        var existing = behaviorRepository.findFirstByUserIdAndProductIdAndType(userId, productId, BehaviorType.FAVORITE);
        if (existing.isPresent()) {
            behaviorRepository.delete(existing.get());
            return false;
        }
        behaviorRepository.findFirstByUserIdAndProductIdAndType(userId, productId, BehaviorType.DISLIKE)
                .ifPresent(behaviorRepository::delete);
        behaviorRepository.save(new Behavior(userId, productId, BehaviorType.FAVORITE, "web", LocalDateTime.now()));
        return true;
    }

    @Transactional(readOnly = true)
    public boolean isFavorite(Long userId, Long productId) {
        return behaviorRepository.findFirstByUserIdAndProductIdAndType(userId, productId, BehaviorType.FAVORITE)
                .isPresent();
    }

    @Transactional(readOnly = true)
    public Set<Long> favoriteIds(Long userId) {
        Set<Long> ids = new LinkedHashSet<>();
        behaviorRepository.findByUserIdAndTypeOrderByCreatedAtDesc(userId, BehaviorType.FAVORITE)
                .forEach(b -> ids.add(b.getProductId()));
        return ids;
    }

    @Transactional(readOnly = true)
    public List<Product> favoriteProducts(Long userId) {
        List<Product> all = productRepository.findAll();
        Map<Long, Product> map = new LinkedHashMap<>();
        all.forEach(p -> map.put(p.getId(), p));
        List<Product> result = new ArrayList<>();
        for (Behavior b : behaviorRepository.findByUserIdAndTypeOrderByCreatedAtDesc(userId, BehaviorType.FAVORITE)) {
            Product p = map.get(b.getProductId());
            if (p != null && result.stream().noneMatch(x -> x.getId().equals(p.getId()))) {
                result.add(p);
            }
        }
        return result;
    }

    @Transactional(readOnly = true)
    public long countByType(Long userId, BehaviorType type) {
        return behaviorRepository.countByUserIdAndType(userId, type);
    }

    @Transactional(readOnly = true)
    public long countAll(Long userId) {
        return behaviorRepository.countByUserId(userId);
    }

    @Transactional(readOnly = true)
    public List<Behavior> recent(Long userId, int limit) {
        return behaviorRepository.findByUserIdOrderByCreatedAtDesc(userId)
                .stream().limit(limit).toList();
    }
}
