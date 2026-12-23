package com.realrec.mall.repo;

import com.realrec.mall.domain.ExperimentMetric;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ExperimentMetricRepository extends JpaRepository<ExperimentMetric, Long> {
    Optional<ExperimentMetric> findByModelKey(String modelKey);
}
