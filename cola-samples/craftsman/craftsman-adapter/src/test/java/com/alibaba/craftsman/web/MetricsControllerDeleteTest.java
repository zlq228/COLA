package com.alibaba.craftsman.web;

import com.alibaba.cola.dto.Response;
import com.alibaba.cola.exception.BizException;
import com.alibaba.craftsman.advice.GlobalExceptionHandler;
import com.alibaba.craftsman.api.MetricsServiceI;
import com.alibaba.craftsman.dto.MetricDeleteCmd;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.concurrent.atomic.AtomicReference;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * MetricsController DELETE /metrics/{metricId} 入口单元测试
 */
public class MetricsControllerDeleteTest {

    @Test
    public void testDeleteMetricAssemblesCmdFromPathAndHeader() throws Exception {
        AtomicReference<MetricDeleteCmd> captured = new AtomicReference<>();
        MockMvc mockMvc = buildMockMvc((cmd) -> {
            captured.set(cmd);
            return Response.buildSuccess();
        });

        mockMvc.perform(delete("/metrics/1001").header("X-Operator-Id", "wangwu"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        Assertions.assertNotNull(captured.get());
        Assertions.assertEquals("1001", captured.get().getMetricId());
        Assertions.assertEquals("wangwu", captured.get().getOperater());
    }

    @Test
    public void testDeleteMetricWithoutHeaderEntersServiceAndReturnsBizFailure() throws Exception {
        MockMvc mockMvc = buildMockMvc((cmd) -> {
            if (cmd.getOperater() == null) {
                throw new BizException("参数不全");
            }
            return Response.buildSuccess();
        });

        mockMvc.perform(delete("/metrics/1001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.errMessage").value("参数不全"));
    }

    @FunctionalInterface
    private interface DeleteHandler {
        Response handle(MetricDeleteCmd cmd);
    }

    private MockMvc buildMockMvc(DeleteHandler handler) throws Exception {
        MetricsServiceI stubService = (MetricsServiceI) Proxy.newProxyInstance(
                MetricsServiceI.class.getClassLoader(),
                new Class<?>[]{MetricsServiceI.class},
                (proxy, method, args) -> {
                    if ("deleteMetric".equals(method.getName())) {
                        return handler.handle((MetricDeleteCmd) args[0]);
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
}
