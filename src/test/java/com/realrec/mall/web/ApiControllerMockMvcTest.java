package com.realrec.mall.web;

import com.realrec.mall.domain.Product;
import com.realrec.mall.service.BehaviorService;
import com.realrec.mall.service.ExperimentMetricsService;
import com.realrec.mall.service.ProductService;
import com.realrec.mall.service.RecommendationResult;
import com.realrec.mall.service.RecommendationService;
import com.realrec.mall.service.TeamRoster;
import com.realrec.mall.service.UserService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * ApiController 接口契约测试：MockMvc + Mockito 隔离 Web 层。
 * 覆盖推荐接口 limit 夹取、行为接口参数校验与未登录拦截。
 */
@WebMvcTest(ApiController.class)
class ApiControllerMockMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private UserService userService;
    @MockBean
    private ProductService productService;
    @MockBean
    private BehaviorService behaviorService;
    @MockBean
    private RecommendationService recommendationService;
    @MockBean
    private ExperimentMetricsService experimentMetricsService;
    @MockBean
    private TeamRoster teamRoster;

    private void stubEmptyRecommendation() {
        when(recommendationService.recommend(anyLong(), anyInt(), anyInt()))
                .thenReturn(new RecommendationResult(List.of(), 0L, true, Map.of(), LocalDateTime.now()));
    }

    @Test
    @DisplayName("M1 limit=0 被夹取为 1，仍返回 200")
    void limitZeroClampedToOne() throws Exception {
        stubEmptyRecommendation();
        when(userService.currentUser(any())).thenReturn(null);

        mockMvc.perform(get("/api/recommendations").param("limit", "0"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.coldStart").value(true));

        verify(recommendationService).recommend(eq(0L), eq(1), eq(0));
    }

    @Test
    @DisplayName("M2 limit=999 被夹取为 24（接口上限）")
    void limitAboveMaxClamped() throws Exception {
        stubEmptyRecommendation();
        when(userService.currentUser(any())).thenReturn(null);

        mockMvc.perform(get("/api/recommendations").param("limit", "999"))
                .andExpect(status().isOk());

        verify(recommendationService).recommend(eq(0L), eq(24), eq(0));
    }

    @Test
    @DisplayName("M3 行为接口缺少 productId 返回 400")
    void recordWithoutProductId() throws Exception {
        mockMvc.perform(post("/api/behaviors")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"CLICK\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.ok").value(false));
    }

    @Test
    @DisplayName("M4 未知行为类型返回 400")
    void recordWithUnknownType() throws Exception {
        when(productService.find(1L)).thenReturn(new Product());
        when(userService.currentUser(any())).thenReturn(null);

        mockMvc.perform(post("/api/behaviors")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":1,\"type\":\"WATCH\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("未知行为类型"));
    }

    @Test
    @DisplayName("M5 未登录用户写行为返回 401")
    void recordWithoutLogin() throws Exception {
        when(productService.find(1L)).thenReturn(new Product());
        when(userService.currentUser(any())).thenReturn(null);

        mockMvc.perform(post("/api/behaviors")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":1,\"type\":\"CLICK\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("请先登录"));

        verify(behaviorService, never()).record(anyLong(), anyLong(), any(), any());
    }
}
