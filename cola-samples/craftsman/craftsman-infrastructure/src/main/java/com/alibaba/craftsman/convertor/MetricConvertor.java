package com.alibaba.craftsman.convertor;


import com.alibaba.craftsman.domain.metrics.MetricItem;
import com.alibaba.craftsman.domain.valueobject.MetricRecord;
import com.alibaba.craftsman.gatewayimpl.database.dataobject.MetricDO;
import org.springframework.beans.BeanUtils;

/**
 * @author frankzhang
 */
public class MetricConvertor{

    public static MetricDO toDataObject(MetricItem metricItem){
        MetricDO metricDO = new MetricDO();
        metricDO.setUserId(metricItem.getMetricOwner().getUserId());
        metricDO.setMainMetric(metricItem.getSubMetric().getParent().getCode());
        metricDO.setSubMetric(metricItem.getSubMetric().getCode());
        metricDO.setMetricItem(metricItem.toJsonString());
        metricDO.setCreator("test");
        metricDO.setModifier("test");
        return metricDO;
    }

    public static MetricRecord toMetricRecord(MetricDO metricDO) {
        if (metricDO == null) {
            return null;
        }
        MetricRecord metricRecord = new MetricRecord();
//        BeanUtils.copyProperties(metricDO, metricRecord);
        metricRecord.setId(metricDO.getId());
        metricRecord.setUserId(metricDO.getUserId());
        metricRecord.setMainMetric(metricDO.getMainMetric());
        metricRecord.setSubMetric(metricDO.getSubMetric());
        metricRecord.setMetricItemJson(metricDO.getMetricItem());
        metricRecord.setCreator(metricDO.getCreator());
        metricRecord.setModifier(metricDO.getModifier());
        return metricRecord;
    }

}
