package com.alibaba.craftsman.gatewayimpl;

import com.alibaba.craftsman.convertor.MetricConvertor;
import com.alibaba.craftsman.domain.valueobject.MetricRecord;
import com.alibaba.craftsman.gatewayimpl.database.MetricMapper;
import com.alibaba.craftsman.gatewayimpl.database.dataobject.MetricDO;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;

/**
 * MetricConvertor 与 MetricGatewayImpl.getById 纯内存单元测试
 */
public class MetricConvertorTest {

    @Test
    public void testToMetricRecordNullSafe() {
        Assertions.assertNull(MetricConvertor.toMetricRecord(null));
    }

    @Test
    public void testToMetricRecordAllSevenFields() {
        MetricDO metricDO = new MetricDO();
        metricDO.setId("1001");
        metricDO.setUserId("zhangsan");
        metricDO.setMainMetric("techInfluence");
        metricDO.setSubMetric("OpenSource");
        metricDO.setMetricItem("{\"repoName\":\"alibaba/COLA\"}");
        metricDO.setCreator("zhangsan");
        metricDO.setModifier("wangwu");

        MetricRecord record = MetricConvertor.toMetricRecord(metricDO);
        Assertions.assertNotNull(record);
        Assertions.assertEquals("1001", record.getId());
        Assertions.assertEquals("zhangsan", record.getUserId());
        Assertions.assertEquals("techInfluence", record.getMainMetric());
        Assertions.assertEquals("OpenSource", record.getSubMetric());
        Assertions.assertEquals("{\"repoName\":\"alibaba/COLA\"}", record.getMetricItemJson());
        Assertions.assertEquals("zhangsan", record.getCreator());
        Assertions.assertEquals("wangwu", record.getModifier());
    }

    @Test
    public void testGatewayGetByIdReturnsRecordOrNull() throws Exception {
        MetricDO existing = new MetricDO();
        existing.setId("1001");
        existing.setUserId("zhangsan");

        MetricMapper stubMapper = (MetricMapper) Proxy.newProxyInstance(
                MetricMapper.class.getClassLoader(),
                new Class<?>[]{MetricMapper.class},
                (proxy, method, args) -> {
                    if ("getById".equals(method.getName())) {
                        return "1001".equals(args[0]) ? existing : null;
                    }
                    return null;
                }
        );

        MetricGatewayImpl gateway = new MetricGatewayImpl();
        Field field = MetricGatewayImpl.class.getDeclaredField("metricMapper");
        field.setAccessible(true);
        field.set(gateway, stubMapper);

        MetricRecord found = gateway.getById("1001");
        Assertions.assertNotNull(found);
        Assertions.assertEquals("zhangsan", found.getUserId());
        Assertions.assertNull(gateway.getById("not-exist"));
    }
}
