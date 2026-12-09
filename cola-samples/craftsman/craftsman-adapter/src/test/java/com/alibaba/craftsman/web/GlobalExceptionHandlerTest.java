package com.alibaba.craftsman.web;

import com.alibaba.cola.exception.BizException;
import com.alibaba.craftsman.advice.GlobalExceptionHandler;
import com.alibaba.craftsman.api.MetricsServiceI;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * GlobalExceptionHandler 轻量级 MockMvc 单元测试（无需启动数据库与完整容器）
 */
public class GlobalExceptionHandlerTest {

    private MockMvc buildMockMvc(RuntimeException exceptionToThrow) throws Exception {
        MetricsServiceI stubService = (MetricsServiceI) Proxy.newProxyInstance(
                MetricsServiceI.class.getClassLoader(),
                new Class<?>[]{MetricsServiceI.class},
                (proxy, method, args) -> {
                    if (exceptionToThrow != null) {
                        throw exceptionToThrow;
                    }
                    return null;
                }
        );

        MetricsController controller = new MetricsController();
        Field field = MetricsController.class.getDeclaredField("metricsService");
        field.setAccessible(true);
        field.set(controller, stubService);

        return MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    public void testValidationFailureShouldReturnParamInvalid() throws Exception {
        MockMvc mockMvc = buildMockMvc(null);
        // 缺少 repoName、repoUrl、starCount、role 等必填字段，触发级联 @Valid 拦截
        String invalidJson = "{\"openSourceMetricCO\":{\"ownerId\":\"zhangsan\"}}";

        mockMvc.perform(post("/metrics/opensource")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.errCode").value("PARAM_INVALID"))
                .andExpect(jsonPath("$.errMessage").isNotEmpty());
    }

    @Test
    public void testMissingRequestParamShouldReturnParamInvalid() throws Exception {
        MockMvc mockMvc = buildMockMvc(null);

        mockMvc.perform(get("/metrics/opensource"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.errCode").value("PARAM_INVALID"))
                .andExpect(jsonPath("$.errMessage").value("缺少必填参数: ownerId"));
    }

    @Test
    public void testMalformedJsonShouldReturnParamInvalid() throws Exception {
        MockMvc mockMvc = buildMockMvc(null);

        mockMvc.perform(post("/metrics/opensource")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{bad json"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.errCode").value("PARAM_INVALID"))
                .andExpect(jsonPath("$.errMessage").value("请求体格式错误"));
    }

    @Test
    public void testBizExceptionShouldExposeBizMessage() throws Exception {
        MockMvc mockMvc = buildMockMvc(
                new BizException("OPENSOURCE_INVALID_REPO_URL", "开源仓库链接不合法"));

        mockMvc.perform(get("/metrics/opensource").param("ownerId", "zhangsan"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.errCode").value("OPENSOURCE_INVALID_REPO_URL"))
                .andExpect(jsonPath("$.errMessage").value("开源仓库链接不合法"));
    }

    @Test
    public void testUnexpectedExceptionShouldBeMaskedAsSysError() throws Exception {
        MockMvc mockMvc = buildMockMvc(
                new RuntimeException("SQLSyntaxErrorException: secret table t_metric"));

        mockMvc.perform(get("/metrics/opensource").param("ownerId", "zhangsan"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.errCode").value("SYS_ERROR"))
                .andExpect(jsonPath("$.errMessage").value("系统繁忙，请稍后重试"));
    }
}
