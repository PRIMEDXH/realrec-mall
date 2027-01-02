package com.realrec.mall.web;

import com.realrec.mall.domain.Behavior;
import com.realrec.mall.repo.BehaviorRepository;
import com.realrec.mall.service.ServingConfigService;
import com.realrec.mall.service.UserService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/**
 * 实验五：越权、异常、边界与输入校验的端到端测试（真实 Spring 上下文 + H2 内存库）。
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class Lab5SecurityBoundaryTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UserService userService;
    @Autowired
    private ServingConfigService servingConfigService;
    @Autowired
    private BehaviorRepository behaviorRepository;

    private MockHttpSession loginDemo() throws Exception {
        MockHttpSession session = new MockHttpSession();
        mockMvc.perform(post("/login").param("username", "demo").param("password", "demo123").session(session))
                .andExpect(status().is3xxRedirection());
        return session;
    }

    private long demoId() {
        return userService.findByUsername("demo").getId();
    }

    @Test
    @DisplayName("S1 未登录访客写行为返回 401，且不产生行为记录（越权写入）")
    void guestCannotWriteBehavior() throws Exception {
        long before = behaviorRepository.countByUserId(demoId());

        mockMvc.perform(post("/api/behaviors")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":1,\"type\":\"CLICK\",\"source\":\"web\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.ok").value(false))
                .andExpect(jsonPath("$.message").value("请先登录"));

        mockMvc.perform(post("/api/behaviors")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":2,\"type\":\"FAVORITE\"}"))
                .andExpect(status().isUnauthorized());

        assertEquals(before, behaviorRepository.countByUserId(demoId()));
    }

    @Test
    @DisplayName("S2 未登录不能上线模型（302 到登录页），登录后可切换；页面只读仍开放")
    void modelActivationRequiresLogin() throws Exception {
        String activeBefore = servingConfigService.active().key();
        mockMvc.perform(get("/team/models")).andExpect(status().isOk());

        mockMvc.perform(post("/team/models/activate").param("key", "v3"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?next=/team/models"));
        assertEquals(activeBefore, servingConfigService.active().key());

        MockHttpSession session = loginDemo();
        mockMvc.perform(post("/team/models/activate").param("key", "v3").session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/team/models"));
        assertEquals("v3", servingConfigService.active().key());

        mockMvc.perform(post("/team/models/activate").param("key", "v1").session(session))
                .andExpect(status().is3xxRedirection());
        assertEquals("v1", servingConfigService.active().key());
    }

    @Test
    @DisplayName("S3 非法模型键不改线上模型，也不误报成功")
    void invalidModelKeyKeepsActive() throws Exception {
        MockHttpSession session = loginDemo();
        mockMvc.perform(post("/team/models/activate").param("key", "v1").session(session));
        String activeBefore = servingConfigService.active().key();

        mockMvc.perform(post("/team/models/activate").param("key", "v9").session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/team/models"));
        assertEquals(activeBefore, servingConfigService.active().key());
    }

    @Test
    @DisplayName("S4 已登录写入超长 source 不报 500，落库截断为 24 字符")
    void longSourceIsTruncated() throws Exception {
        MockHttpSession session = loginDemo();
        String longSource = "x".repeat(60);
        mockMvc.perform(post("/api/behaviors").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":1,\"type\":\"CLICK\",\"source\":\"" + longSource + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(true))
                .andExpect(jsonPath("$.guest").value(false));

        Behavior latest = behaviorRepository.findByUserIdOrderByCreatedAtDesc(demoId()).get(0);
        assertEquals(24, latest.getSource().length());
        assertEquals("x".repeat(24), latest.getSource());
    }

    @Test
    @DisplayName("S5 行为接口异常输入矩阵：坏 JSON 400、缺字段 400、未知商品 400、错误方法 405、错误类型 415")
    void abnormalBehaviorRequests() throws Exception {
        MockHttpSession session = loginDemo();

        mockMvc.perform(post("/api/behaviors").session(session)
                        .contentType(MediaType.APPLICATION_JSON).content("{bad json"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/behaviors").session(session)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"type\":\"CLICK\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("缺少商品或行为类型"));
        mockMvc.perform(post("/api/behaviors").session(session)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"productId\":999999,\"type\":\"CLICK\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("商品不存在"));
        mockMvc.perform(post("/api/behaviors").session(session)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"productId\":1,\"type\":\"WATCH\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("未知行为类型"));
        mockMvc.perform(get("/api/behaviors")).andExpect(status().isMethodNotAllowed());
        mockMvc.perform(post("/api/behaviors").session(session)
                        .contentType(MediaType.TEXT_PLAIN).content("{\"productId\":1,\"type\":\"CLICK\"}"))
                .andExpect(status().isUnsupportedMediaType());
    }

    @Test
    @DisplayName("S6 推荐接口与商品路径的边界：limit 夹取 1..24、refresh 负数归零、非法 id 400、不存在商品回列表")
    void boundaryClampsAndInvalidIds() throws Exception {
        mockMvc.perform(get("/api/recommendations").param("limit", "0"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items.length()").value(1));
        mockMvc.perform(get("/api/recommendations").param("limit", "-7"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items.length()").value(1));
        mockMvc.perform(get("/api/recommendations").param("limit", "999").param("refresh", "-3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(org.hamcrest.Matchers.lessThanOrEqualTo(24)));
        mockMvc.perform(get("/api/recommendations").param("limit", "abc"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/product/999999"))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/products"));
        mockMvc.perform(get("/product/abc")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/products").param("sort", "unknown-sort")).andExpect(status().isOk());
        mockMvc.perform(get("/team/mobile").param("scene", "unknown")).andExpect(status().isOk());
    }

    @Test
    @DisplayName("S7 注册边界：用户名 2/17 位、密码 5 位、昵称 17 字、重复用户名均被拒，合法注册成功")
    void registerBoundaries() throws Exception {
        MockHttpSession session = new MockHttpSession();
        mockMvc.perform(post("/register").session(session)
                        .param("username", "ab").param("password", "secret1"))
                .andExpect(status().isOk()).andExpect(view().name("register"));
        mockMvc.perform(post("/register").session(session)
                        .param("username", "abcdefghijklmnopq").param("password", "secret1"))
                .andExpect(status().isOk()).andExpect(view().name("register"));
        mockMvc.perform(post("/register").session(session)
                        .param("username", "lab5user").param("password", "12345"))
                .andExpect(status().isOk()).andExpect(view().name("register"));
        mockMvc.perform(post("/register").session(session)
                        .param("username", "lab5user").param("password", "secret1")
                        .param("nickname", "一二三四五六七八九十一二三四五六七"))
                .andExpect(status().isOk()).andExpect(view().name("register"));
        mockMvc.perform(post("/register").session(session)
                        .param("username", "demo").param("password", "secret1"))
                .andExpect(status().isOk()).andExpect(view().name("register"));
        mockMvc.perform(post("/register").session(session)
                        .param("username", "Lab5User").param("password", "secret1").param("nickname", "实验五"))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/"));
        assertTrue(userService.isLoggedIn(session));

        MockHttpSession second = new MockHttpSession();
        mockMvc.perform(post("/register").session(second)
                        .param("username", "lab5user").param("password", "secret1"))
                .andExpect(status().isOk()).andExpect(view().name("register"));
    }

    @Test
    @DisplayName("S8 登录 next 参数：外站、协议相对、反斜杠与控制字符一律回首页，站内路径保留")
    void loginNextIsSanitized() throws Exception {
        String[] bad = {"//evil.example", "/\\evil.example", "https://evil.example", "/\tevil"};
        for (String next : bad) {
            MockHttpSession session = new MockHttpSession();
            mockMvc.perform(post("/login").session(session)
                            .param("username", "demo").param("password", "demo123").param("next", next))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrl("/"));
        }
        MockHttpSession ok = new MockHttpSession();
        mockMvc.perform(post("/login").session(ok)
                        .param("username", "demo").param("password", "demo123").param("next", "/team/models"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/team/models"));
    }

    @Test
    @DisplayName("S9 实验页与团队页文案与实际落库一致（不再出现“进程内计数，重启重置”）")
    void experimentCopyMatchesPersistence() throws Exception {
        mockMvc.perform(get("/team/experiment"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                        .string(org.hamcrest.Matchers.containsString("重启保留")))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                        .string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("重启重置"))));
        assertFalse(servingConfigService.models().isEmpty());
    }
}
