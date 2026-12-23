package com.realrec.mall.service;

import com.realrec.mall.domain.ExperimentMetric;
import com.realrec.mall.repo.ExperimentMetricRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * A/B 实验指标计数：曝光与点击按模型版本落到 H2 表 experiment_metric。
 *
 * <p>单实例部署下用方法级 synchronized 串行化“读-改-写”，
 * 表上的 model_key 唯一约束兜底防止重复行；多实例部署需改为数据库原子累加。</p>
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
        ExperimentMetric metric = repository.findByModelKey(key).orElseGet(() -> new ExperimentMetric(key));
        metric.addExposure();
        repository.save(metric);
    }

    public synchronized void recordClick(String key) {
        if (key == null || key.isBlank()) {
            return;
        }
        ExperimentMetric metric = repository.findByModelKey(key).orElseGet(() -> new ExperimentMetric(key));
        metric.addClick();
        repository.save(metric);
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
