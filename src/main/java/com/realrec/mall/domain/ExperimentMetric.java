package com.realrec.mall.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * A/B 实验指标：按模型版本累计曝光与点击，落库后重启不归零。
 */
@Entity
@Table(name = "experiment_metric", uniqueConstraints = @UniqueConstraint(columnNames = "model_key"))
public class ExperimentMetric {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "model_key", nullable = false, length = 32)
    private String modelKey;

    @Column(nullable = false)
    private long exposures;

    @Column(nullable = false)
    private long clicks;

    public ExperimentMetric() {
    }

    public ExperimentMetric(String modelKey) {
        this.modelKey = modelKey;
    }

    public ExperimentMetric(String modelKey, long exposures, long clicks) {
        this.modelKey = modelKey;
        this.exposures = exposures;
        this.clicks = clicks;
    }

    public Long getId() {
        return id;
    }

    public String getModelKey() {
        return modelKey;
    }

    public long getExposures() {
        return exposures;
    }

    public long getClicks() {
        return clicks;
    }

    public void addExposure() {
        this.exposures++;
    }

    public void addClick() {
        this.clicks++;
    }
}
