package com.realrec.mall.web;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/**
 * 页面与接口集成测试：真实 Spring 上下文 + H2 内存库 + 种子数据，覆盖首页、列表、详情、
 * 我的、算法页、团队五个模块、登录注册与行为埋点接口。
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class WebPagesIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("W1 首页、列表、详情、收藏、我的、算法页与健康检查均可访问")
    void pagesRender() throws Exception {
        mockMvc.perform(get("/")).andExpect(status().isOk()).andExpect(view().name("home"));
        mockMvc.perform(get("/").param("refresh", "1")).andExpect(status().isOk());
        mockMvc.perform(get("/products")).andExpect(status().isOk()).andExpect(view().name("products"));
        mockMvc.perform(get("/products").param("sort", "price-asc").param("q", "咖啡")
                        .param("category", "coffee"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/products").param("sort", "price-desc")).andExpect(status().isOk());
        mockMvc.perform(get("/products").param("sort", "rating")).andExpect(status().isOk());
        mockMvc.perform(get("/product/1")).andExpect(status().isOk()).andExpect(view().name("product"));
        mockMvc.perform(get("/product/999999")).andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/products"));
        mockMvc.perform(get("/favorites")).andExpect(status().isOk());
        mockMvc.perform(get("/me")).andExpect(status().isOk()).andExpect(view().name("me"));
        mockMvc.perform(get("/algorithm")).andExpect(status().isOk());
        mockMvc.perform(get("/health")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
        mockMvc.perform(get("/api/recommendations").param("limit", "8"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items").isArray());
        mockMvc.perform(get("/api/recommendations").param("limit", "999").param("refresh", "2"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("W2 团队五个模块可访问，分组切换与模型上线生效")
    void teamPagesRender() throws Exception {
        mockMvc.perform(get("/team")).andExpect(status().isOk()).andExpect(view().name("team"));
        mockMvc.perform(get("/team/features")).andExpect(status().isOk());
        mockMvc.perform(get("/team/recall")).andExpect(status().isOk());
        mockMvc.perform(get("/team/experiment")).andExpect(status().isOk());
        mockMvc.perform(post("/team/experiment/toggle")).andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/team/experiment"));
        mockMvc.perform(get("/team/experiment")).andExpect(status().isOk());
        mockMvc.perform(get("/team/mobile")).andExpect(status().isOk());
        mockMvc.perform(get("/team/mobile").param("scene", "lunch")).andExpect(status().isOk());
        mockMvc.perform(get("/team/mobile").param("scene", "night")).andExpect(status().isOk());
        mockMvc.perform(get("/team/models")).andExpect(status().isOk());
        mockMvc.perform(post("/team/models/activate").param("key", "v2"))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login?next=/team/models"));
        MockHttpSession session = new MockHttpSession();
        mockMvc.perform(post("/login").param("username", "demo").param("password", "demo123").session(session))
                .andExpect(status().is3xxRedirection());
        mockMvc.perform(post("/team/models/activate").param("key", "v2").session(session))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/team/models"));
        mockMvc.perform(get("/team/models").session(session)).andExpect(status().isOk());
        mockMvc.perform(get("/team/experiment").session(session)).andExpect(status().isOk());
        mockMvc.perform(post("/team/models/activate").param("key", "not-exist").session(session))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/team/models"));
        mockMvc.perform(post("/team/models/activate").param("key", "v1").session(session))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/team/models"));
    }

    @Test
    @DisplayName("W3 登录后行为埋点写库，收藏切换与曝光点击计数生效")
    void loginAndBehaviorFlow() throws Exception {
        MockHttpSession session = new MockHttpSession();
        mockMvc.perform(post("/login").param("username", "demo").param("password", "demo123")
                        .param("next", "/me").session(session))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/me"));

        mockMvc.perform(get("/").session(session)).andExpect(status().isOk());
        mockMvc.perform(get("/me").session(session)).andExpect(status().isOk());

        mockMvc.perform(post("/api/behaviors").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":1,\"type\":\"CLICK\",\"source\":\"home\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(true))
                .andExpect(jsonPath("$.type").value("CLICK"));

        mockMvc.perform(post("/api/behaviors").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":2,\"type\":\"FAVORITE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.favorite").value(true));

        mockMvc.perform(post("/api/behaviors").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":2,\"type\":\"FAVORITE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.favorite").value(false));

        mockMvc.perform(post("/api/behaviors").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":3,\"type\":\"VIEW\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/behaviors").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":4,\"type\":\"DISLIKE\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/favorites").session(session)).andExpect(status().isOk());
        mockMvc.perform(get("/me").session(session)).andExpect(status().isOk());
        mockMvc.perform(get("/product/1").session(session)).andExpect(status().isOk());
        mockMvc.perform(get("/login").session(session)).andExpect(status().is3xxRedirection());
        mockMvc.perform(get("/register").session(session)).andExpect(status().is3xxRedirection());
        mockMvc.perform(post("/logout").session(session)).andExpect(status().is3xxRedirection());
        mockMvc.perform(get("/logout")).andExpect(status().is3xxRedirection());
    }

    @Test
    @DisplayName("W4 登录失败、注册校验与注册成功分支")
    void authBranches() throws Exception {
        mockMvc.perform(get("/login")).andExpect(status().isOk()).andExpect(view().name("login"));
        mockMvc.perform(get("/login").param("next", "//evil.example")).andExpect(status().isOk());
        mockMvc.perform(get("/login").param("next", "/me")).andExpect(status().isOk());
        mockMvc.perform(get("/register")).andExpect(status().isOk()).andExpect(view().name("register"));

        mockMvc.perform(post("/login").param("username", "demo").param("password", "wrong-pass"))
                .andExpect(status().isOk()).andExpect(view().name("login"));

        MockHttpSession session = new MockHttpSession();
        mockMvc.perform(post("/register").param("username", "A").param("password", "secret1").session(session))
                .andExpect(status().isOk()).andExpect(view().name("register"));
        mockMvc.perform(post("/register").param("username", "tester01").param("password", "123").session(session))
                .andExpect(status().isOk());
        mockMvc.perform(post("/register").param("username", "tester01").param("password", "secret1")
                        .param("nickname", "这是一个超过十六个字的超长昵称用于校验边界").session(session))
                .andExpect(status().isOk());
        mockMvc.perform(post("/register").param("username", "tester01").param("password", "secret1")
                        .param("nickname", "测试员").session(session))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/"));
        mockMvc.perform(post("/register").param("username", "tester01").param("password", "secret1"))
                .andExpect(status().isOk()).andExpect(view().name("register"));
    }
}
