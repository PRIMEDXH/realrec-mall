package com.realrec.mall.service;

import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 进程内 A/B 指标计数：曝光与点击，重启后重置，用于课堂演示。
 */
@Service
public class ExperimentMetricsService {

    private final Map<String, Long> exposures = new ConcurrentHashMap<>();
    private final Map<String, Long> clicks = new ConcurrentHashMap<>();

    public void recordExposure(String key) {
        if (key != null && !key.isBlank()) {
            exposures.merge(key, 1L, Long::sum);
        }
    }

    public void recordClick(String key) {
        if (key != null && !key.isBlank()) {
            clicks.merge(key, 1L, Long::sum);
        }
    }

    public long exposures(String key) {
        return exposures.getOrDefault(key, 0L);
    }

    public long clicks(String key) {
        return clicks.getOrDefault(key, 0L);
    }

    public int ctr(String key) {
        long exposure = exposures(key);
        if (exposure <= 0) {
            return 0;
        }
        return (int) Math.round(clicks(key) * 100.0 / exposure);
    }
}
