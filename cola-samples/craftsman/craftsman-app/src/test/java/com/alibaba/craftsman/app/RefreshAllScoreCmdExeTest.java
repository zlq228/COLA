package com.alibaba.craftsman.app;

import com.alibaba.cola.dto.Response;
import com.alibaba.cola.dto.SingleResponse;
import com.alibaba.cola.exception.BizException;
import com.alibaba.cola.exception.SysException;
import com.alibaba.craftsman.command.RefreshAllScoreCmdExe;
import com.alibaba.craftsman.command.RefreshScoreCmdExe;
import com.alibaba.craftsman.config.ScoreRefreshThreadPoolConfig;
import com.alibaba.craftsman.domain.gateway.UserProfileGateway;
import com.alibaba.craftsman.domain.user.UserProfile;
import com.alibaba.craftsman.domain.valueobject.UserIdCursor;
import com.alibaba.craftsman.dto.RefreshAllScoreCmd;
import com.alibaba.craftsman.dto.RefreshScoreCmd;
import com.alibaba.craftsman.dto.clientobject.RefreshAllScoreCO;
import org.junit.Assert;
import org.junit.Test;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

/**
 * 全员游标分批 + 有界线程池并发刷分（RefreshAllScoreCmdExe）单元测试
 */
public class RefreshAllScoreCmdExeTest {

    @Test
    public void testCursorPaginationWithMultiBatchAndFailureIsolation() throws Exception {
        // 故意使用带跳号的主键 ID，验证游标按真实主键 id 推进（绝非 lastId += batchSize）
        List<UserIdCursor> allUsers = Arrays.asList(
                new UserIdCursor(1001L, "u1"),
                new UserIdCursor(1005L, "u2"),
                new UserIdCursor(1012L, "u3"), // 模拟外部 RPC 超时抛 SysException
                new UserIdCursor(1020L, "u4"),
                new UserIdCursor(1099L, "u5")  // 模拟档案异常抛 BizException
        );

        List<Long> queriedLastIds = new ArrayList<>();
        UserProfileGateway stubGateway = buildCursorGateway(allUsers, queriedLastIds, null);

        Set<String> succeededUsers = ConcurrentHashMap.newKeySet();
        RefreshScoreCmdExe stubSingleExe = new RefreshScoreCmdExe() {
            @Override
            public Response execute(RefreshScoreCmd cmd) {
                if ("u3".equals(cmd.getUserId())) {
                    throw new SysException("RPC_TIMEOUT", "Bug系统调用超时");
                }
                if ("u5".equals(cmd.getUserId())) {
                    throw new BizException("员工档案异常");
                }
                succeededUsers.add(cmd.getUserId());
                return Response.buildSuccess();
            }
        };

        // 使用真实的有界线程池验证并发执行 + 批末汇聚无并发丢数
        ThreadPoolTaskExecutor realExecutor = (ThreadPoolTaskExecutor) new ScoreRefreshThreadPoolConfig().scoreRefreshExecutor();
        try {
            RefreshAllScoreCmdExe cmdExe = buildCmdExe(stubGateway, stubSingleExe, realExecutor);
            RefreshAllScoreCmd cmd = new RefreshAllScoreCmd();
            cmd.setBatchSize(2);

            SingleResponse<RefreshAllScoreCO> resp = cmdExe.execute(cmd);

            Assert.assertTrue(resp.isSuccess());
            RefreshAllScoreCO co = resp.getData();
            Assert.assertNotNull(co);
            Assert.assertEquals(5, co.getTotalCount());
            Assert.assertEquals(3, co.getSuccessCount());
            Assert.assertEquals(2, co.getFailCount());
            Assert.assertEquals(Arrays.asList("u3", "u5"), co.getFailedUserIds());

            // 确认非失败员工全部成功刷分
            Assert.assertEquals(3, succeededUsers.size());
            Assert.assertTrue(succeededUsers.containsAll(Arrays.asList("u1", "u2", "u4")));

            // 验证游标精确翻页 3 次：0 -> 1005 -> 1020，第 3 批只有 1 条 (< 2) 自动结束
            Assert.assertEquals(Arrays.asList(0L, 1005L, 1020L), queriedLastIds);
        } finally {
            realExecutor.shutdown();
        }
    }

    @Test
    public void testSingleUserReturnsFailureResponseShouldBeCountedAsFail() throws Exception {
        List<UserIdCursor> allUsers = Arrays.asList(
                new UserIdCursor(1L, "okUser"),
                new UserIdCursor(2L, "failRespUser")
        );
        UserProfileGateway stubGateway = buildCursorGateway(allUsers, new ArrayList<>(), null);

        RefreshScoreCmdExe stubSingleExe = new RefreshScoreCmdExe() {
            @Override
            public Response execute(RefreshScoreCmd cmd) {
                if ("failRespUser".equals(cmd.getUserId())) {
                    return Response.buildFailure("BIZ_ERR", "单人刷新返回失败");
                }
                return Response.buildSuccess();
            }
        };

        RefreshAllScoreCmdExe cmdExe = buildCmdExe(stubGateway, stubSingleExe, Runnable::run);
        RefreshAllScoreCmd cmd = new RefreshAllScoreCmd();
        cmd.setBatchSize(10);

        SingleResponse<RefreshAllScoreCO> resp = cmdExe.execute(cmd);
        Assert.assertTrue(resp.isSuccess());
        RefreshAllScoreCO co = resp.getData();
        Assert.assertEquals(2, co.getTotalCount());
        Assert.assertEquals(1, co.getSuccessCount());
        Assert.assertEquals(1, co.getFailCount());
        Assert.assertEquals(Collections.singletonList("failRespUser"), co.getFailedUserIds());
    }

    @Test
    public void testExactMultipleOfBatchSizeTerminatesCleanly() throws Exception {
        // 4 个员工且 batchSize = 2（整数倍边界），第 3 次查库返回空后应干净退出不死循环
        List<UserIdCursor> allUsers = Arrays.asList(
                new UserIdCursor(10L, "u1"),
                new UserIdCursor(20L, "u2"),
                new UserIdCursor(30L, "u3"),
                new UserIdCursor(40L, "u4")
        );
        List<Long> queriedLastIds = new ArrayList<>();
        UserProfileGateway stubGateway = buildCursorGateway(allUsers, queriedLastIds, null);
        RefreshScoreCmdExe stubSingleExe = new RefreshScoreCmdExe() {
            @Override
            public Response execute(RefreshScoreCmd cmd) {
                return Response.buildSuccess();
            }
        };

        RefreshAllScoreCmdExe cmdExe = buildCmdExe(stubGateway, stubSingleExe, Runnable::run);
        RefreshAllScoreCmd cmd = new RefreshAllScoreCmd();
        cmd.setBatchSize(2);

        SingleResponse<RefreshAllScoreCO> resp = cmdExe.execute(cmd);
        Assert.assertEquals(4, resp.getData().getTotalCount());
        Assert.assertEquals(4, resp.getData().getSuccessCount());
        Assert.assertEquals(0, resp.getData().getFailCount());
        Assert.assertEquals(Arrays.asList(0L, 20L, 40L), queriedLastIds);
    }

    @Test
    public void testEmptyDatabaseReturnsZeroSummary() throws Exception {
        UserProfileGateway stubGateway = buildCursorGateway(Collections.emptyList(), new ArrayList<>(), null);
        RefreshScoreCmdExe stubSingleExe = new RefreshScoreCmdExe() {
            @Override
            public Response execute(RefreshScoreCmd cmd) {
                Assert.fail("空库不应触发单人刷分");
                return Response.buildSuccess();
            }
        };

        RefreshAllScoreCmdExe cmdExe = buildCmdExe(stubGateway, stubSingleExe, Runnable::run);
        SingleResponse<RefreshAllScoreCO> resp = cmdExe.execute(new RefreshAllScoreCmd());

        Assert.assertTrue(resp.isSuccess());
        Assert.assertEquals(0, resp.getData().getTotalCount());
        Assert.assertEquals(0, resp.getData().getSuccessCount());
        Assert.assertEquals(0, resp.getData().getFailCount());
        Assert.assertTrue(resp.getData().getFailedUserIds().isEmpty());
    }

    @Test
    public void testNullOrNonPositiveBatchSizeUsesDefault200() throws Exception {
        AtomicInteger capturedBatchSize = new AtomicInteger(-1);
        UserProfileGateway stubGateway = buildCursorGateway(Collections.emptyList(), new ArrayList<>(), capturedBatchSize);
        RefreshScoreCmdExe stubSingleExe = new RefreshScoreCmdExe();

        RefreshAllScoreCmdExe cmdExe = buildCmdExe(stubGateway, stubSingleExe, Runnable::run);

        cmdExe.execute(null);
        Assert.assertEquals(200, capturedBatchSize.get());

        capturedBatchSize.set(-1);
        RefreshAllScoreCmd invalidCmd = new RefreshAllScoreCmd();
        invalidCmd.setBatchSize(-5);
        cmdExe.execute(invalidCmd);
        Assert.assertEquals(200, capturedBatchSize.get());
    }

    private UserProfileGateway buildCursorGateway(List<UserIdCursor> allUsers,
                                                  List<Long> queriedLastIds,
                                                  AtomicInteger capturedBatchSize) {
        return new UserProfileGateway() {
            @Override public void create(UserProfile userProfile) { }
            @Override public void update(UserProfile userProfile) { }
            @Override public UserProfile getByUserId(String userId) { return null; }

            @Override
            public List<UserIdCursor> listUserIdsAfterId(long lastId, int batchSize) {
                queriedLastIds.add(lastId);
                if (capturedBatchSize != null) {
                    capturedBatchSize.set(batchSize);
                }
                return allUsers.stream()
                        .filter(u -> u.getId() > lastId)
                        .limit(batchSize)
                        .collect(Collectors.toList());
            }
        };
    }

    private RefreshAllScoreCmdExe buildCmdExe(UserProfileGateway gateway,
                                              RefreshScoreCmdExe singleExe,
                                              Executor executor) throws Exception {
        RefreshAllScoreCmdExe cmdExe = new RefreshAllScoreCmdExe();
        injectField(cmdExe, "userProfileGateway", gateway);
        injectField(cmdExe, "refreshScoreCmdExe", singleExe);
        injectField(cmdExe, "scoreRefreshExecutor", executor);
        return cmdExe;
    }

    private void injectField(Object target, String fieldName, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }
}
