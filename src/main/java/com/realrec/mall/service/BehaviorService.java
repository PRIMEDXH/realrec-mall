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
        Behavior behavior = new Behavior(userId, productId, type,
                source == null || source.isBlank() ? "web" : source, LocalDateTime.now());
        return behaviorRepository.save(behavior);
    }

    @Transactional
    public boolean toggleFavorite(Long userId, Long productId) {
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
