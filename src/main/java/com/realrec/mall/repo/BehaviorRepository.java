package com.realrec.mall.repo;

import com.realrec.mall.domain.Behavior;
import com.realrec.mall.domain.BehaviorType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface BehaviorRepository extends JpaRepository<Behavior, Long> {
    List<Behavior> findByUserIdOrderByCreatedAtDesc(Long userId);
    List<Behavior> findByUserIdAndTypeOrderByCreatedAtDesc(Long userId, BehaviorType type);
    Optional<Behavior> findFirstByUserIdAndProductIdAndType(Long userId, Long productId, BehaviorType type);
    long countByUserId(Long userId);
    long countByUserIdAndType(Long userId, BehaviorType type);
    void deleteByUserIdAndProductIdAndType(Long userId, Long productId, BehaviorType type);

    /**
     * 近 N 天行为窗口：不再全表加载，配合 behaviors(created_at, product_id) 索引。
     */
    List<Behavior> findByCreatedAtAfterOrderByCreatedAtDesc(LocalDateTime since);

    /**
     * 协同过滤候选裁剪：只找出与本人在近 N 天有 >= minShared 个共同商品的用户。
     */
    @Query("select b.userId from Behavior b "
            + "where b.userId <> :me and b.productId in :productIds and b.createdAt >= :since "
            + "group by b.userId having count(distinct b.productId) >= :minShared")
    List<Long> findSimilarUserIds(@Param("me") Long me,
                                  @Param("productIds") Collection<Long> productIds,
                                  @Param("since") LocalDateTime since,
                                  @Param("minShared") long minShared);

    /**
     * 只加载候选相似用户在行为窗口内的行为。
     */
    List<Behavior> findByUserIdInAndCreatedAtAfter(Collection<Long> userIds, LocalDateTime since);
}
