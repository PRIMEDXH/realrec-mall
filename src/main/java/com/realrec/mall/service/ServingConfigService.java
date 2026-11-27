package com.realrec.mall.service;

import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 在线模型与 A/B 分流配置。
 */
@Service
public class ServingConfigService {

    public static final String SESSION_VARIANT = "abVariant";
    public static final String SESSION_MODEL = "servedModel";

    private final List<ModelVersion> models = List.of(
            new ModelVersion("v1", "v1.0 稳定版", "均衡融合",
                    0.45, 0.35, 0.20,
                    "共现、内容、热度均衡，兼顾发现与稳定。"),
            new ModelVersion("v2", "v2.0 内容增强", "兴趣优先",
                    0.25, 0.55, 0.20,
                    "提高内容标签权重，强化兴趣匹配与可解释性。"),
            new ModelVersion("v3", "v3.0 热度探索", "热点探索",
                    0.30, 0.30, 0.40,
                    "提高实时热度权重，适合新品曝光与热点场景。")
    );

    private final AtomicReference<String> activeKey = new AtomicReference<>("v1");

    public List<ModelVersion> models() {
        return models;
    }

    public ModelVersion active() {
        return byKey(activeKey.get());
    }

    public ModelVersion byKey(String key) {
        return models.stream()
                .filter(m -> m.key().equals(key))
                .findFirst()
                .orElse(models.get(0));
    }

    /**
     * 挑战模型：用于 A/B 实验 B 组。
     */
    public ModelVersion challenger() {
        return "v2".equals(active().key()) ? byKey("v3") : byKey("v2");
    }

    public void activate(String key) {
        if (models.stream().anyMatch(m -> m.key().equals(key))) {
            activeKey.set(key);
        }
    }

    /**
     * 按用户稳定分桶，首次访问写入 session。未登录的演示用户按 session 分桶。
     */
    public String variant(HttpSession session, Long userId) {
        Object current = session.getAttribute(SESSION_VARIANT);
        if (current instanceof String value && ("A".equals(value) || "B".equals(value))) {
            return value;
        }
        long seed = userId != null && userId > 0
                ? userId
                : Math.abs(session.getId().hashCode());
        String assigned = seed % 2 == 0 ? "A" : "B";
        session.setAttribute(SESSION_VARIANT, assigned);
        return assigned;
    }

    public String toggleVariant(HttpSession session, Long userId) {
        String next = "A".equals(variant(session, userId)) ? "B" : "A";
        session.setAttribute(SESSION_VARIANT, next);
        return next;
    }

    public ModelVersion modelForVariant(String variant) {
        return "B".equals(variant) ? challenger() : active();
    }
}
