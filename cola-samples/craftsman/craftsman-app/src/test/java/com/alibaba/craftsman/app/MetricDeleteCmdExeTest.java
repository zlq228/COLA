package com.alibaba.craftsman.app;

import com.alibaba.cola.dto.Response;
import com.alibaba.cola.exception.BizException;
import com.alibaba.craftsman.command.MetricDeleteCmdExe;
import com.alibaba.craftsman.domain.gateway.MetricGateway;
import com.alibaba.craftsman.domain.gateway.UserProfileGateway;
import com.alibaba.craftsman.domain.metrics.MetricItem;
import com.alibaba.craftsman.domain.metrics.SubMetric;
import com.alibaba.craftsman.domain.metrics.appquality.AppMetric;
import com.alibaba.craftsman.domain.metrics.devquality.BugMetric;
import com.alibaba.craftsman.domain.user.UserProfile;
import com.alibaba.craftsman.domain.valueobject.MetricRecord;
import com.alibaba.craftsman.dto.MetricDeleteCmd;
import com.alibaba.craftsman.validator.MetricDeleteValidator;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

import java.lang.reflect.Field;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 指标安全删除（MetricDeleteCmdExe + MetricDeleteValidator + MetricPermissionDomainService）应用层编排单元测试
 */
public class MetricDeleteCmdExeTest {

    private Map<String, MetricRecord> metricStore;
    private Map<String, UserProfile> userStore;
    private AtomicBoolean deletedCalled;
    private AtomicReference<String> deletedMetricId;
    private AtomicReference<String> deletedOperator;

    private MetricDeleteCmdExe cmdExe;

    @Before
    public void setUp() throws Exception {
        metricStore = new HashMap<>();
        userStore = new HashMap<>();
        deletedCalled = new AtomicBoolean(false);
        deletedMetricId = new AtomicReference<>();
        deletedOperator = new AtomicReference<>();

        // 准备测试数据：张三(技术部普通员工)、李四(技术部普通员工)、王五(技术部主管)、赵六(市场部主管)
        userStore.put("zhangsan", buildUser("zhangsan", "技术部", "n"));
        userStore.put("lisi", buildUser("lisi", "技术部", "n"));
        userStore.put("wangwu", buildUser("wangwu", "技术部", "y"));
        userStore.put("zhaoliu", buildUser("zhaoliu", "市场部", "y"));

        MetricRecord record = new MetricRecord();
        record.setId("1001");
        record.setUserId("zhangsan");
        record.setMainMetric("techInfluence");
        record.setSubMetric("OpenSource");
        record.setMetricItemJson("{\"repoName\":\"alibaba/COLA\"}");
        metricStore.put("1001", record);

        MetricGateway stubMetricGateway = new MetricGateway() {
            @Override public void save(MetricItem metricItem) { }
            @Override public List<SubMetric> listByTechContribution(String userId) { return Collections.emptyList(); }
            @Override public List<SubMetric> listByTechInfluence(String userId) { return Collections.emptyList(); }
            @Override public BugMetric getBugMetric(String userId) { return null; }
            @Override public AppMetric getAppMetric(String userId) { return null; }

            @Override
            public void delete(String id, String operator) {
                deletedCalled.set(true);
                deletedMetricId.set(id);
                deletedOperator.set(operator);
            }

            @Override
            public MetricRecord getById(String id) {
                return metricStore.get(id);
            }
        };

        UserProfileGateway stubUserProfileGateway = new UserProfileGateway() {
            @Override public void create(UserProfile userProfile) { }
            @Override public void update(UserProfile userProfile) { }
            @Override public UserProfile getByUserId(String userId) { return userStore.get(userId); }
        };

        MetricDeleteValidator validator = new MetricDeleteValidator();
        injectField(validator, "userProfileGateway", stubUserProfileGateway);
        injectField(validator, "metricGateway", stubMetricGateway);

        cmdExe = new MetricDeleteCmdExe();
        injectField(cmdExe, "metricGateway", stubMetricGateway);
        injectField(cmdExe, "metricDeleteValidator", validator);
    }

    @Test
    public void testNullCmdShouldThrowBizException() {
        assertBizException(() -> cmdExe.execute(null));
        Assert.assertFalse("参数非法不应触发删除", deletedCalled.get());
    }

    @Test
    public void testBlankMetricIdOrOperatorShouldThrowBizException() {
        MetricDeleteCmd blankMetricCmd = new MetricDeleteCmd();
        blankMetricCmd.setMetricId("   ");
        blankMetricCmd.setOperater("zhangsan");
        assertBizException(() -> cmdExe.execute(blankMetricCmd));

        MetricDeleteCmd blankOperatorCmd = new MetricDeleteCmd();
        blankOperatorCmd.setMetricId("1001");
        blankOperatorCmd.setOperater("   ");
        assertBizException(() -> cmdExe.execute(blankOperatorCmd));

        Assert.assertFalse("空参数不应触发删除", deletedCalled.get());
    }

    @Test
    public void testOperatorNotFoundShouldThrowBizException() {
        MetricDeleteCmd cmd = buildCmd("1001", "ghost");
        assertBizException(() -> cmdExe.execute(cmd));
        Assert.assertFalse("操作人不存在不应触发删除", deletedCalled.get());
    }

    @Test
    public void testMetricNotFoundShouldThrowBizException() {
        MetricDeleteCmd cmd = buildCmd("9999", "zhangsan");
        assertBizException(() -> cmdExe.execute(cmd));
        Assert.assertFalse("指标不存在不应触发删除", deletedCalled.get());
    }

    @Test
    public void testMetricOwnerNotFoundShouldThrowBizException() {
        MetricRecord orphanRecord = new MetricRecord();
        orphanRecord.setId("1002");
        orphanRecord.setUserId("missing_owner");
        metricStore.put("1002", orphanRecord);

        MetricDeleteCmd cmd = buildCmd("1002", "wangwu");
        assertBizException(() -> cmdExe.execute(cmd));
        Assert.assertFalse("归属人档案不存在不应触发删除", deletedCalled.get());
    }

    @Test
    public void testSameDepColleagueShouldBeRejected() {
        MetricDeleteCmd cmd = buildCmd("1001", "lisi");
        assertBizException(() -> cmdExe.execute(cmd));
        Assert.assertFalse("同部门普通同事无权删除他人指标", deletedCalled.get());
    }

    @Test
    public void testCrossDepManagerShouldBeRejected() {
        MetricDeleteCmd cmd = buildCmd("1001", "zhaoliu");
        assertBizException(() -> cmdExe.execute(cmd));
        Assert.assertFalse("跨部门主管无权删除他人指标", deletedCalled.get());
    }

    @Test
    public void testOwnerDeleteSuccessWithTrim() {
        // 带前后空格验证 trim() 生效
        MetricDeleteCmd cmd = buildCmd(" 1001 ", " zhangsan ");
        Response resp = cmdExe.execute(cmd);

        Assert.assertTrue(resp.isSuccess());
        Assert.assertTrue(deletedCalled.get());
        Assert.assertEquals("1001", deletedMetricId.get());
        Assert.assertEquals("zhangsan", deletedOperator.get());
    }

    @Test
    public void testSameDepManagerDeleteSuccessRecordsManagerAsOperator() {
        MetricDeleteCmd cmd = buildCmd("1001", "wangwu");
        Response resp = cmdExe.execute(cmd);

        Assert.assertTrue(resp.isSuccess());
        Assert.assertTrue(deletedCalled.get());
        Assert.assertEquals("1001", deletedMetricId.get());
        // 关键断言：主管帮下属删除时，审计记录的 operator 必须是主管 wangwu，而不是归属人 zhangsan
        Assert.assertEquals("wangwu", deletedOperator.get());
    }

    private MetricDeleteCmd buildCmd(String metricId, String operator) {
        MetricDeleteCmd cmd = new MetricDeleteCmd();
        cmd.setMetricId(metricId);
        cmd.setOperater(operator);
        return cmd;
    }

    private UserProfile buildUser(String userId, String dep, String isManager) {
        UserProfile profile = new UserProfile(userId);
        profile.setDep(dep);
        profile.setIsManager(isManager);
        return profile;
    }

    private void assertBizException(Runnable action) {
        try {
            action.run();
            Assert.fail("预期应抛出 BizException");
        } catch (BizException expected) {
            Assert.assertNotNull(expected.getMessage());
        }
    }

    private void injectField(Object target, String fieldName, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }
}
