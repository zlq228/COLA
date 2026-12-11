package com.alibaba.craftsman.app;

import com.alibaba.cola.dto.MultiResponse;
import com.alibaba.cola.dto.Response;
import com.alibaba.craftsman.command.OpenSourceMetricAddCmdExe;
import com.alibaba.craftsman.command.query.OpenSourceMetricQryExe;
import com.alibaba.craftsman.domain.gateway.MetricGateway;
import com.alibaba.craftsman.domain.metrics.MetricItem;
import com.alibaba.craftsman.domain.metrics.SubMetric;
import com.alibaba.craftsman.domain.metrics.SubMetricType;
import com.alibaba.craftsman.domain.metrics.appquality.AppMetric;
import com.alibaba.craftsman.domain.metrics.devquality.BugMetric;
import com.alibaba.craftsman.domain.metrics.techinfluence.OpenSourceMetricItem;
import com.alibaba.craftsman.domain.metrics.techinfluence.OpenSourceRoleEnum;
import com.alibaba.craftsman.domain.valueobject.MetricRecord;
import com.alibaba.craftsman.dto.OpenSourceMetricAddCmd;
import com.alibaba.craftsman.dto.OpenSourceMetricQry;
import com.alibaba.craftsman.dto.clientobject.OpenSourceMetricCO;
import com.alibaba.craftsman.gatewayimpl.database.MetricMapper;
import com.alibaba.craftsman.gatewayimpl.database.dataobject.MetricDO;
import org.junit.Assert;
import org.junit.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 开源项目贡献指标 应用层（写编排 + 读查询）单元测试（零外部依赖，纯内存 Stub）
 */
public class OpenSourceMetricExeTest {

    @Test
    public void testAddOpenSourceMetric() throws Exception {
        AtomicReference<MetricItem> savedRef = new AtomicReference<>();
        MetricGateway stubGateway = new MetricGateway() {
            @Override
            public void save(MetricItem metricItem) {
                savedRef.set(metricItem);
            }
            @Override public List<SubMetric> listByTechContribution(String userId) { return Collections.emptyList(); }
            @Override public List<SubMetric> listByTechInfluence(String userId) { return Collections.emptyList(); }
            @Override public BugMetric getBugMetric(String userId) { return null; }
            @Override public AppMetric getAppMetric(String userId) { return null; }
            @Override public void delete(String metricId, String userId) { }
            @Override public MetricRecord getById(String id) { return null; }
        };

        OpenSourceMetricAddCmdExe cmdExe = new OpenSourceMetricAddCmdExe();
        injectField(cmdExe, "metricGateway", stubGateway);

        OpenSourceMetricCO co = new OpenSourceMetricCO();
        co.setOwnerId("zhangsan");
        co.setRepoName("alibaba/COLA");
        co.setRepoUrl("https://github.com/alibaba/COLA");
        co.setStarCount(250L);
        co.setRole("CORE");

        OpenSourceMetricAddCmd cmd = new OpenSourceMetricAddCmd();
        cmd.setOpenSourceMetricCO(co);

        Response resp = cmdExe.execute(cmd);
        Assert.assertTrue(resp.isSuccess());

        MetricItem saved = savedRef.get();
        Assert.assertTrue(saved instanceof OpenSourceMetricItem);
        OpenSourceMetricItem item = (OpenSourceMetricItem) saved;
        Assert.assertEquals(SubMetricType.OpenSource.getMetricSubTypeCode(), item.getSubMetric().getCode());
        Assert.assertNotNull("落库前 repoUrl 值对象不能为 null", item.getRepoUrl());
        Assert.assertEquals("https://github.com/alibaba/COLA", item.getRepoUrl().getValue());
        Assert.assertEquals(OpenSourceRoleEnum.CORE, item.getRole());
        Assert.assertEquals(3.75, item.calculateScore(), 0.01);
    }

    @Test
    public void testListOpenSourceMetrics() throws Exception {
        // 模拟数据库里真实存着的 MetricDO（metric_item 是 OpenSourceMetricItem 序列化后的 JSON）
        OpenSourceMetricItem storedItem = new OpenSourceMetricItem(
                "zhangsan", "alibaba/COLA", "https://github.com/alibaba/COLA", 250, "CORE");
        MetricDO metricDO = new MetricDO();
        metricDO.setUserId("zhangsan");
        metricDO.setSubMetric(SubMetricType.OpenSource.getMetricSubTypeCode());
        metricDO.setMetricItem(storedItem.toJsonString());

        MetricMapper stubMapper = (MetricMapper) Proxy.newProxyInstance(
                MetricMapper.class.getClassLoader(),
                new Class<?>[]{MetricMapper.class},
                (proxy, method, args) -> {
                    if ("listBySubMetric".equals(method.getName())) {
                        return Collections.singletonList(metricDO);
                    }
                    return null;
                }
        );

        OpenSourceMetricQryExe qryExe = new OpenSourceMetricQryExe();
        injectField(qryExe, "metricMapper", stubMapper);

        OpenSourceMetricQry qry = new OpenSourceMetricQry();
        qry.setOwnerId("zhangsan");

        MultiResponse<OpenSourceMetricCO> resp = qryExe.execute(qry);
        Assert.assertTrue(resp.isSuccess());
        Assert.assertEquals(1, resp.getData().size());

        OpenSourceMetricCO result = resp.getData().get(0);
        Assert.assertEquals("zhangsan", result.getOwnerId());
        Assert.assertEquals("alibaba/COLA", result.getRepoName());
        // 关键校验：前端拿到的必须是干净 URL 字符串，而不是 {"repoUrl":"..."}
        Assert.assertEquals("https://github.com/alibaba/COLA", result.getRepoUrl());
        Assert.assertEquals(Long.valueOf(250L), result.getStarCount());
        Assert.assertEquals("CORE", result.getRole());
        Assert.assertEquals("核心维护者", result.getRoleDesc());
        Assert.assertEquals(Double.valueOf(3.75), result.getScore());
    }

    private void injectField(Object target, String fieldName, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }
}
