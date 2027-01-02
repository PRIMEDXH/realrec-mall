package com.realrec.mall.service;

import com.realrec.mall.domain.Behavior;
import com.realrec.mall.domain.BehaviorType;
import com.realrec.mall.domain.ExperimentMetric;
import com.realrec.mall.domain.User;
import com.realrec.mall.repo.BehaviorRepository;
import com.realrec.mall.repo.ExperimentMetricRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 实验五并发测试：指标计数、推荐只读并发、行为写入与收藏切换的竞态。
 */
@SpringBootTest
@ActiveProfiles("test")
class Lab5ConcurrencyTest {

    @Autowired
    private ExperimentMetricsService metricsService;
    @Autowired
    private ExperimentMetricRepository metricRepository;
    @Autowired
    private RecommendationService recommendationService;
    @Autowired
    private BehaviorService behaviorService;
    @Autowired
    private BehaviorRepository behaviorRepository;
    @Autowired
    private UserService userService;

    private static void runConcurrently(int threads, int perThread, Runnable task) throws InterruptedException {
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);
        for (int t = 0; t < threads; t++) {
            pool.submit(() -> {
                try {
                    start.await();
                    for (int i = 0; i < perThread; i++) {
                        task.run();
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    done.countDown();
                }
            });
        }
        start.countDown();
        assertTrue(done.await(30, TimeUnit.SECONDS), "并发任务应在 30 秒内完成");
        pool.shutdownNow();
    }

    @Test
    @DisplayName("C1 16 线程并发记曝光与点击，计数精确且只生成一行")
    void concurrentMetricsAreExact() throws InterruptedException {
        String key = "cc-" + System.nanoTime();
        try {
            runConcurrently(16, 50, () -> metricsService.recordExposure(key));
            runConcurrently(16, 25, () -> metricsService.recordClick(key));

            assertEquals(800L, metricsService.exposures(key));
            assertEquals(400L, metricsService.clicks(key));
            assertEquals(50, metricsService.ctr(key));
            List<ExperimentMetric> rows = metricRepository.findAll().stream()
                    .filter(m -> key.equals(m.getModelKey())).toList();
            assertEquals(1, rows.size(), "同一 model_key 只应有一行");
        } finally {
            metricRepository.findByModelKey(key).ifPresent(metricRepository::delete);
        }
    }

    @Test
    @DisplayName("C2 8 线程并发调用推荐接口，结果条数稳定且无重复商品")
    void concurrentRecommendIsStable() throws InterruptedException {
        Long uid = userService.findByUsername("demo").getId();
        AtomicInteger calls = new AtomicInteger();
        List<String> errors = java.util.Collections.synchronizedList(new ArrayList<>());
        runConcurrently(8, 20, () -> {
            try {
                RecommendationResult result = recommendationService.recommend(uid, 8, 0);
                calls.incrementAndGet();
                if (result.getItems().size() != 8) {
                    errors.add("size=" + result.getItems().size());
                }
                long distinct = result.getItems().stream()
                        .map(r -> r.getProduct().getId()).distinct().count();
                if (distinct != 8) {
                    errors.add("distinct=" + distinct);
                }
            } catch (RuntimeException e) {
                errors.add(e.getClass().getSimpleName());
            }
        });
        assertEquals(160, calls.get());
        assertTrue(errors.isEmpty(), "并发推荐出现异常：" + errors);
    }

    @Test
    @DisplayName("C3 10 线程并发写行为，落库条数不丢不重")
    void concurrentBehaviorWritesAllPersist() throws InterruptedException {
        Long uid = userService.findByUsername("demo").getId();
        long before = behaviorRepository.countByUserId(uid);
        runConcurrently(10, 1, () -> behaviorService.record(uid, 5L, BehaviorType.CLICK, "conc"));
        assertEquals(before + 10, behaviorRepository.countByUserId(uid));
    }

    @Test
    @DisplayName("C4 10 线程并发收藏同一商品（偶数次切换），最终应取消收藏且不残留重复行")
    void concurrentFavoriteToggleKeepsSingleState() throws InterruptedException {
        String name = "c" + Long.toString(System.nanoTime(), 36);
        User user = userService.register(name, "secret1", "并发用户");
        Long productId = 6L;

        runConcurrently(10, 1, () -> behaviorService.toggleFavorite(user.getId(), productId));

        List<Behavior> favorites = behaviorRepository.findByUserIdOrderByCreatedAtDesc(user.getId()).stream()
                .filter(b -> b.getType() == BehaviorType.FAVORITE && productId.equals(b.getProductId()))
                .toList();
        assertEquals(0, favorites.size(), "10 次切换后应回到未收藏，实际残留 " + favorites.size() + " 行");
        assertFalse(behaviorService.isFavorite(user.getId(), productId));
    }
}
