package com.alibaba.craftsman.gatewayimpl.rpc;

import com.alibaba.cola.exception.SysException;
import com.alibaba.craftsman.domain.metrics.appquality.AppMetric;
import com.alibaba.craftsman.domain.metrics.devquality.BugMetric;
import com.alibaba.craftsman.gatewayimpl.MetricGatewayImpl;
import com.alibaba.craftsman.gatewayimpl.rpc.dataobject.AppMetricDO;
import com.alibaba.craftsman.gatewayimpl.rpc.dataobject.BugMetricDO;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * 外部 RPC 防腐层（BugMetricRpcClient / AppMetricRpcClient + MetricGatewayImpl）单元测试
 */
public class MetricRpcAntiCorruptionTest {

    @Test
    public void testBugMetricNormalReturnsDomainModel() throws Exception {
        BugMetricMapper stubMapper = new BugMetricMapper() {
            @Override
            public BugMetricDO getByUserId(String userId) {
                BugMetricDO data = new BugMetricDO();
                data.setBugCount(2);
                data.setCheckInCodeCount(1000);
                return data;
            }
        };
        MetricGatewayImpl gateway = buildGateway(stubMapper, new AppMetricMapper());

        BugMetric bugMetric = gateway.getBugMetric("zhangsan");
        Assertions.assertNotNull(bugMetric);
        Assertions.assertEquals(1, bugMetric.getMetricItemList().size());
    }

    @Test
    public void testBugMetricNullReturnsFailFastSysExceptionWithoutDoubleWrap() throws Exception {
        BugMetricMapper nullMapper = new BugMetricMapper() {
            @Override
            public BugMetricDO getByUserId(String userId) {
                return null;
            }
        };
        MetricGatewayImpl gateway = buildGateway(nullMapper, new AppMetricMapper());

        SysException ex = Assertions.assertThrows(SysException.class, () -> gateway.getBugMetric("zhangsan"));
        Assertions.assertEquals("RPC_BUG_METRIC_EMPTY", ex.getErrCode());
        Assertions.assertNull(ex.getCause(), "内部主动抛出的 SysException 不应被二次套娃包装");
    }

    @Test
    public void testBugMetricRpcTimeoutWrapsIntoSysExceptionWithCause() throws Exception {
        RuntimeException rootCause = new RuntimeException("Dubbo invoke timeout after 1000ms");
        BugMetricMapper timeoutMapper = new BugMetricMapper() {
            @Override
            public BugMetricDO getByUserId(String userId) {
                throw rootCause;
            }
        };
        MetricGatewayImpl gateway = buildGateway(timeoutMapper, new AppMetricMapper());

        SysException ex = Assertions.assertThrows(SysException.class, () -> gateway.getBugMetric("zhangsan"));
        Assertions.assertEquals("RPC_BUG_METRIC_ERROR", ex.getErrCode());
        Assertions.assertSame(rootCause, ex.getCause(), "必须保留原始根因异常堆栈");
    }

    @Test
    public void testAppMetricNormalAndFiltersNullElements() throws Exception {
        AppMetricDO app1 = new AppMetricDO();
        app1.setAppName("order-app");
        app1.setCyclomaticComplexityCount(10);
        app1.setDuplicatedMethodCount(5);
        app1.setLongMethodCount(3);
        app1.setBlockedCodeConductCount(1);

        AppMetricMapper stubMapper = new AppMetricMapper() {
            @Override
            public List<AppMetricDO> listByUserId(String userId) {
                // 故意掺杂一个 null 元素验证防腐层过滤
                return Arrays.asList(app1, null);
            }
        };
        MetricGatewayImpl gateway = buildGateway(new BugMetricMapper(), stubMapper);

        AppMetric appMetric = gateway.getAppMetric("zhangsan");
        Assertions.assertNotNull(appMetric);
        Assertions.assertEquals(1, appMetric.getMetricItemList().size());
    }

    @Test
    public void testAppMetricNullFallsBackToEmptyAppMetric() throws Exception {
        AppMetricMapper nullMapper = new AppMetricMapper() {
            @Override
            public List<AppMetricDO> listByUserId(String userId) {
                return null;
            }
        };
        MetricGatewayImpl gateway = buildGateway(new BugMetricMapper(), nullMapper);

        AppMetric appMetric = gateway.getAppMetric("newcomer");
        Assertions.assertNotNull(appMetric);
        Assertions.assertTrue(appMetric.getMetricItemList().isEmpty());
    }

    @Test
    public void testAppMetricEmptyListReturnsEmptyAppMetric() throws Exception {
        AppMetricMapper emptyMapper = new AppMetricMapper() {
            @Override
            public List<AppMetricDO> listByUserId(String userId) {
                return Collections.emptyList();
            }
        };
        MetricGatewayImpl gateway = buildGateway(new BugMetricMapper(), emptyMapper);

        AppMetric appMetric = gateway.getAppMetric("newcomer");
        Assertions.assertNotNull(appMetric);
        Assertions.assertTrue(appMetric.getMetricItemList().isEmpty());
    }

    @Test
    public void testAppMetricRpcFailureWrapsIntoSysExceptionWithCause() throws Exception {
        RuntimeException rootCause = new RuntimeException("Connection refused to app-quality-service");
        AppMetricMapper failMapper = new AppMetricMapper() {
            @Override
            public List<AppMetricDO> listByUserId(String userId) {
                throw rootCause;
            }
        };
        MetricGatewayImpl gateway = buildGateway(new BugMetricMapper(), failMapper);

        SysException ex = Assertions.assertThrows(SysException.class, () -> gateway.getAppMetric("zhangsan"));
        Assertions.assertEquals("RPC_APP_METRIC_ERROR", ex.getErrCode());
        Assertions.assertSame(rootCause, ex.getCause(), "必须保留原始根因异常堆栈");
    }

    private MetricGatewayImpl buildGateway(BugMetricMapper bugMapper, AppMetricMapper appMapper) throws Exception {
        BugMetricRpcClient bugClient = new BugMetricRpcClient();
        injectField(bugClient, "bugMetricMapper", bugMapper);

        AppMetricRpcClient appClient = new AppMetricRpcClient();
        injectField(appClient, "appMetricMapper", appMapper);

        MetricGatewayImpl gateway = new MetricGatewayImpl();
        injectField(gateway, "bugMetricRpcClient", bugClient);
        injectField(gateway, "appMetricRpcClient", appClient);
        return gateway;
    }

    private void injectField(Object target, String fieldName, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }
}
