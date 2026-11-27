package com.realrec.mall.repo;

import com.realrec.mall.domain.Behavior;
import com.realrec.mall.domain.BehaviorType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BehaviorRepository extends JpaRepository<Behavior, Long> {
    List<Behavior> findByUserIdOrderByCreatedAtDesc(Long userId);
    List<Behavior> findByUserIdAndTypeOrderByCreatedAtDesc(Long userId, BehaviorType type);
    Optional<Behavior> findFirstByUserIdAndProductIdAndType(Long userId, Long productId, BehaviorType type);
    long countByUserId(Long userId);
    long countByUserIdAndType(Long userId, BehaviorType type);
    void deleteByUserIdAndProductIdAndType(Long userId, Long productId, BehaviorType type);
}
