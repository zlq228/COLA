package com.alibaba.craftsman.command.query;

import com.alibaba.cola.dto.MultiResponse;
import com.alibaba.craftsman.assembler.OpenSourceMetricAssembler;
import com.alibaba.craftsman.domain.metrics.SubMetricType;
import com.alibaba.craftsman.domain.metrics.techinfluence.OpenSourceMetricItem;
import com.alibaba.craftsman.dto.OpenSourceMetricQry;
import com.alibaba.craftsman.dto.clientobject.OpenSourceMetricCO;
import com.alibaba.craftsman.gatewayimpl.database.MetricMapper;
import com.alibaba.craftsman.gatewayimpl.database.dataobject.MetricDO;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.List;

@Component
public class OpenSourceMetricQryExe {
    @Resource
    private MetricMapper metricMapper;

    public MultiResponse<OpenSourceMetricCO> execute(OpenSourceMetricQry cmd) {
        List<MetricDO> metricDOList = metricMapper.listBySubMetric(
                cmd.getOwnerId(), SubMetricType.OpenSource.getMetricSubTypeCode());
        List<OpenSourceMetricCO> openSourceMetricCOList = new ArrayList<>();
        metricDOList.forEach(metricDO -> {
            OpenSourceMetricItem item = OpenSourceMetricItem.valueOf(metricDO.getMetricItem());
            openSourceMetricCOList.add(OpenSourceMetricAssembler.toCO(metricDO.getUserId(), item));
        });
        return MultiResponse.of(openSourceMetricCOList);
    }
}
