package com.realrec.mall.service;

import com.realrec.mall.domain.ExperimentMetric;
import com.realrec.mall.repo.ExperimentMetricRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * A/B 实验指标计数：曝光与点击按模型版本落到 H2 表 experiment_metric。
 *
 * <p>实验五优化：由“查询-累加-保存”两次事务改为单条原子 UPDATE（incrementExposures /
 * incrementClicks），首次无行时插入 (1,0) 或 (0,1)，唯一约束冲突则回退为 UPDATE。
 * 单实例下仍用 synchronized 串行化首行插入；多实例部署的计数一致性仍是遗留项。</p>
 */
@Service
public class ExperimentMetricsService {

    private final ExperimentMetricRepository repository;

    public ExperimentMetricsService(ExperimentMetricRepository repository) {
        this.repository = repository;
    }

    public synchronized void recordExposure(String key) {
        if (key == null || key.isBlank()) {
            return;
        }
        if (repository.incrementExposures(key) > 0) {
            return;
        }
        try {
            repository.save(new ExperimentMetric(key, 1L, 0L));
        } catch (DataIntegrityViolationException e) {
            repository.incrementExposures(key);
        }
    }

    public synchronized void recordClick(String key) {
        if (key == null || key.isBlank()) {
            return;
        }
        if (repository.incrementClicks(key) > 0) {
            return;
        }
        try {
            repository.save(new ExperimentMetric(key, 0L, 1L));
        } catch (DataIntegrityViolationException e) {
            repository.incrementClicks(key);
        }
    }

    @Transactional(readOnly = true)
    public long exposures(String key) {
        return repository.findByModelKey(key).map(ExperimentMetric::getExposures).orElse(0L);
    }

    @Transactional(readOnly = true)
    public long clicks(String key) {
        return repository.findByModelKey(key).map(ExperimentMetric::getClicks).orElse(0L);
    }

    @Transactional(readOnly = true)
    public int ctr(String key) {
        long exposure = exposures(key);
        if (exposure <= 0) {
            return 0;
        }
        return (int) Math.round(clicks(key) * 100.0 / exposure);
    }

    @Transactional
    public void reset() {
        repository.deleteAll();
    }
}
