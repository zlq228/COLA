package com.alibaba.craftsman.config;

import com.alibaba.craftsman.domain.valueobject.UserIdCursor;
import com.alibaba.craftsman.gatewayimpl.UserProfileGatewayImpl;
import com.alibaba.craftsman.gatewayimpl.database.UserProfileMapper;
import com.alibaba.craftsman.gatewayimpl.database.dataobject.UserProfileDO;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;

/**
 * 第 3 块基础设施层单元测试：有界线程池配置 + UserProfileGateway 游标查询
 */
public class ScoreRefreshThreadPoolConfigTest {

    @Test
    public void testThreadPoolConfigParametersAndExecution() {
        ScoreRefreshThreadPoolConfig config = new ScoreRefreshThreadPoolConfig();
        Executor executor = config.scoreRefreshExecutor();

        Assertions.assertTrue(executor instanceof ThreadPoolTaskExecutor);
        ThreadPoolTaskExecutor taskExecutor = (ThreadPoolTaskExecutor) executor;
        try {
            Assertions.assertEquals(4, taskExecutor.getCorePoolSize());
            Assertions.assertEquals(8, taskExecutor.getMaxPoolSize());
            Assertions.assertEquals(200, taskExecutor.getQueueCapacity());
            Assertions.assertEquals("score-refresh-", taskExecutor.getThreadNamePrefix());
            Assertions.assertTrue(
                    taskExecutor.getThreadPoolExecutor().getRejectedExecutionHandler() instanceof ThreadPoolExecutor.CallerRunsPolicy,
                    "拒绝策略必须为 CallerRunsPolicy 以提供背压保护"
            );

            // 验证线程池已初始化且实际在 score-refresh- 线程中执行
            String workerThreadName = CompletableFuture.supplyAsync(
                    () -> Thread.currentThread().getName(), executor
            ).join();
            Assertions.assertTrue(workerThreadName.startsWith("score-refresh-"),
                    "实际工作线程名应带 score-refresh- 前缀，实际为: " + workerThreadName);
        } finally {
            taskExecutor.shutdown();
        }
    }

    @Test
    public void testUserProfileGatewayListUserIdsAfterIdMapsCursors() throws Exception {
        UserProfileDO u1 = new UserProfileDO();
        u1.setId(1001L);
        u1.setUserId("zhangsan");
        UserProfileDO u2 = new UserProfileDO();
        u2.setId(1005L);
        u2.setUserId("lisi");

        UserProfileGatewayImpl gateway = buildGatewayWithMapperResult(Arrays.asList(u1, u2));

        List<UserIdCursor> cursors = gateway.listUserIdsAfterId(0L, 200);
        Assertions.assertEquals(2, cursors.size());
        Assertions.assertEquals(Long.valueOf(1001L), cursors.get(0).getId());
        Assertions.assertEquals("zhangsan", cursors.get(0).getUserId());
        Assertions.assertEquals(Long.valueOf(1005L), cursors.get(1).getId());
        Assertions.assertEquals("lisi", cursors.get(1).getUserId());
    }

    @Test
    public void testUserProfileGatewayListUserIdsAfterIdNullSafe() throws Exception {
        UserProfileGatewayImpl nullGateway = buildGatewayWithMapperResult(null);
        List<UserIdCursor> nullResult = nullGateway.listUserIdsAfterId(0L, 200);
        Assertions.assertNotNull(nullResult);
        Assertions.assertTrue(nullResult.isEmpty());

        UserProfileGatewayImpl emptyGateway = buildGatewayWithMapperResult(Collections.emptyList());
        List<UserIdCursor> emptyResult = emptyGateway.listUserIdsAfterId(0L, 200);
        Assertions.assertNotNull(emptyResult);
        Assertions.assertTrue(emptyResult.isEmpty());
    }

    private UserProfileGatewayImpl buildGatewayWithMapperResult(List<UserProfileDO> result) throws Exception {
        UserProfileMapper stubMapper = (UserProfileMapper) Proxy.newProxyInstance(
                UserProfileMapper.class.getClassLoader(),
                new Class<?>[]{UserProfileMapper.class},
                (proxy, method, args) -> {
                    if ("listUserIdsAfterId".equals(method.getName())) {
                        return result;
                    }
                    return null;
                }
        );
        UserProfileGatewayImpl gateway = new UserProfileGatewayImpl();
        Field field = UserProfileGatewayImpl.class.getDeclaredField("userProfileMapper");
        field.setAccessible(true);
        field.set(gateway, stubMapper);
        return gateway;
    }
}
