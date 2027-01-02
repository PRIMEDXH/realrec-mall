package com.realrec.mall.repo;

import com.realrec.mall.domain.ExperimentMetric;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

public interface ExperimentMetricRepository extends JpaRepository<ExperimentMetric, Long> {
    Optional<ExperimentMetric> findByModelKey(String modelKey);

    /**
     * 原子累加曝光数：单条 UPDATE 完成读改写，避免“查-改-存”两次事务。
     * 仓库方法自带事务，调用返回时已提交，配合服务层 synchronized 保证单实例串行。
     */
    @Transactional
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update ExperimentMetric m set m.exposures = m.exposures + 1 where m.modelKey = :key")
    int incrementExposures(@Param("key") String key);

    @Transactional
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update ExperimentMetric m set m.clicks = m.clicks + 1 where m.modelKey = :key")
    int incrementClicks(@Param("key") String key);
}
