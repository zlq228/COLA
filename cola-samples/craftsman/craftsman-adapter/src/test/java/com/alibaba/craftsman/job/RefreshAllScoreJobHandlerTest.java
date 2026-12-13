package com.alibaba.craftsman.job;

import com.alibaba.cola.dto.SingleResponse;
import com.alibaba.craftsman.api.UserProfileServiceI;
import com.alibaba.craftsman.dto.RefreshAllScoreCmd;
import com.alibaba.craftsman.dto.clientobject.RefreshAllScoreCO;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 定时全员刷分薄入口（RefreshAllScoreJobHandler）单元测试
 */
public class RefreshAllScoreJobHandlerTest {

    @Test
    public void testExecuteDelegatesToUserProfileServiceWithBatchSize() throws Exception {
        AtomicReference<RefreshAllScoreCmd> capturedCmd = new AtomicReference<>();
        RefreshAllScoreCO summary = new RefreshAllScoreCO();
        summary.setTotalCount(10);
        summary.setSuccessCount(10);
        summary.setFailCount(0);
        summary.setFailedUserIds(Collections.emptyList());

        RefreshAllScoreJobHandler handler = buildJobHandler(cmd -> {
            capturedCmd.set(cmd);
            return SingleResponse.of(summary);
        });

        handler.execute();

        Assertions.assertNotNull(capturedCmd.get());
        Assertions.assertEquals(Integer.valueOf(200), capturedCmd.get().getBatchSize());
    }

    @Test
    public void testExecuteHandlesPartialFailureWithoutThrowing() throws Exception {
        RefreshAllScoreCO summary = new RefreshAllScoreCO();
        summary.setTotalCount(3);
        summary.setSuccessCount(2);
        summary.setFailCount(1);
        summary.setFailedUserIds(Collections.singletonList("u2"));

        RefreshAllScoreJobHandler handler = buildJobHandler(cmd -> SingleResponse.of(summary));

        Assertions.assertDoesNotThrow(handler::execute);
    }

    @Test
    public void testExecuteHandlesNullOrFailureResponseSafely() throws Exception {
        RefreshAllScoreJobHandler nullRespHandler = buildJobHandler(cmd -> null);
        Assertions.assertDoesNotThrow(nullRespHandler::execute);

        RefreshAllScoreJobHandler failRespHandler = buildJobHandler(
                cmd -> SingleResponse.buildFailure("SYS_ERROR", "数据库连接失败"));
        Assertions.assertDoesNotThrow(failRespHandler::execute);
    }

    @FunctionalInterface
    private interface RefreshAllHandler {
        SingleResponse<RefreshAllScoreCO> handle(RefreshAllScoreCmd cmd);
    }

    private RefreshAllScoreJobHandler buildJobHandler(RefreshAllHandler handler) throws Exception {
        UserProfileServiceI stubService = (UserProfileServiceI) Proxy.newProxyInstance(
                UserProfileServiceI.class.getClassLoader(),
                new Class<?>[]{UserProfileServiceI.class},
                (proxy, method, args) -> {
                    if ("refreshAllScore".equals(method.getName())) {
                        return handler.handle((RefreshAllScoreCmd) args[0]);
                    }
                    return null;
                }
        );

        RefreshAllScoreJobHandler jobHandler = new RefreshAllScoreJobHandler();
        Field field = RefreshAllScoreJobHandler.class.getDeclaredField("userProfileService");
        field.setAccessible(true);
        field.set(jobHandler, stubService);
        return jobHandler;
    }
}
