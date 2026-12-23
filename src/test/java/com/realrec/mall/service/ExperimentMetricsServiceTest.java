package com.realrec.mall.service;

import com.realrec.mall.domain.ExperimentMetric;
import com.realrec.mall.repo.ExperimentMetricRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * A/B 指标服务单元测试：曝光/点击累计、首次建行、空键忽略与点击率计算。
 */
@ExtendWith(MockitoExtension.class)
class ExperimentMetricsServiceTest {

    @Mock
    private ExperimentMetricRepository repository;

    @InjectMocks
    private ExperimentMetricsService service;

    @Test
    @DisplayName("E1 首次曝光创建记录，空键与 null 直接忽略")
    void firstExposureCreatesRow() {
        when(repository.findByModelKey("v1")).thenReturn(Optional.empty());
        when(repository.save(any(ExperimentMetric.class))).thenAnswer(inv -> inv.getArgument(0));

        service.recordExposure("v1");
        service.recordExposure("  ");
        service.recordExposure(null);
        service.recordClick("");
        service.recordClick(null);

        verify(repository).save(any(ExperimentMetric.class));
        verify(repository, never()).findByModelKey("  ");
        verify(repository, never()).findByModelKey("");
    }

    @Test
    @DisplayName("E2 已有记录时曝光与点击原地累加")
    void existingRowAccumulates() {
        ExperimentMetric metric = new ExperimentMetric("v1");
        when(repository.findByModelKey("v1")).thenReturn(Optional.of(metric));
        when(repository.save(any(ExperimentMetric.class))).thenAnswer(inv -> inv.getArgument(0));

        service.recordExposure("v1");
        service.recordExposure("v1");
        service.recordClick("v1");

        assertEquals(2L, metric.getExposures());
        assertEquals(1L, metric.getClicks());
        assertNotNull(metric.getModelKey());
        verify(repository, org.mockito.Mockito.times(3)).save(metric);
    }

    @Test
    @DisplayName("E3 查询与点击率：无记录为 0，四舍五入为整数百分比")
    void queryAndCtr() {
        ExperimentMetric metric = new ExperimentMetric("v2");
        metric.addExposure();
        metric.addExposure();
        metric.addExposure();
        metric.addExposure();
        metric.addClick();
        when(repository.findByModelKey("v2")).thenReturn(Optional.of(metric));
        when(repository.findByModelKey("v1")).thenReturn(Optional.empty());

        assertEquals(4L, service.exposures("v2"));
        assertEquals(1L, service.clicks("v2"));
        assertEquals(25, service.ctr("v2"));
        assertEquals(0L, service.exposures("v1"));
        assertEquals(0L, service.clicks("v1"));
        assertEquals(0, service.ctr("v1"));
    }

    @Test
    @DisplayName("E4 重置清空指标表")
    void resetDeletesAll() {
        service.reset();
        verify(repository).deleteAll();
    }
}
