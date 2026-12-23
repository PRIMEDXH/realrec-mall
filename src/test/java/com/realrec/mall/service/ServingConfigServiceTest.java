package com.realrec.mall.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 在线模型与 A/B 分桶配置单元测试。
 */
class ServingConfigServiceTest {

    @Test
    @DisplayName("C1 三个模型版本、在线模型切换与挑战模型选择")
    void modelsAndActivation() {
        ServingConfigService service = new ServingConfigService();
        List<ModelVersion> models = service.models();
        assertEquals(3, models.size());
        assertEquals("v1", service.active().key());
        assertEquals("v2", service.byKey("v2").key());
        assertEquals("v1", service.byKey("not-exist").key());
        assertEquals("v2", service.challenger().key());

        service.activate("v2");
        assertEquals("v2", service.active().key());
        assertEquals("v3", service.challenger().key());

        service.activate("not-exist");
        assertEquals("v2", service.active().key());

        service.activate("v3");
        assertEquals("v3", service.active().key());
        assertEquals("v2", service.challenger().key());
    }

    @Test
    @DisplayName("C2 登录用户按 id 稳定分桶，会话已分桶时保持不变")
    void variantStableByUser() {
        ServingConfigService service = new ServingConfigService();
        MockHttpSession sessionA = new MockHttpSession();
        assertEquals("A", service.variant(sessionA, 2L));
        assertEquals("A", service.variant(sessionA, 2L));

        MockHttpSession sessionB = new MockHttpSession();
        assertEquals("B", service.variant(sessionB, 3L));

        MockHttpSession preset = new MockHttpSession();
        preset.setAttribute(ServingConfigService.SESSION_VARIANT, "B");
        assertEquals("B", service.variant(preset, 2L));
    }

    @Test
    @DisplayName("C3 游客按会话分桶，切换分组在两个组之间翻转")
    void guestVariantAndToggle() {
        ServingConfigService service = new ServingConfigService();
        MockHttpSession guest = new MockHttpSession();
        String first = service.variant(guest, 0L);
        assertTrue("A".equals(first) || "B".equals(first));
        assertEquals(first, service.variant(guest, 0L));
        assertEquals("A".equals(first) ? "B" : "A", service.toggleVariant(guest, 0L));
        assertEquals(first, service.toggleVariant(guest, 0L));
    }

    @Test
    @DisplayName("C4 分组对应模型与版本权重百分比")
    void modelForVariantAndLabels() {
        ServingConfigService service = new ServingConfigService();
        assertEquals(service.active(), service.modelForVariant("A"));
        assertEquals(service.challenger(), service.modelForVariant("B"));
        assertNotEquals(service.modelForVariant("A").key(), service.modelForVariant("B").key());

        ModelVersion version = new ModelVersion("v9", "测试版", "标签", 0.456, 0.35, 0.194, "说明");
        assertEquals(46, version.getCfPercent());
        assertEquals(35, version.getContentPercent());
        assertEquals(19, version.getHotPercent());
        assertEquals("46 / 35 / 19", version.getWeightLabel());
    }
}
