package com.alibaba.craftsman.domain.valueobject;

import lombok.Data;

@Data
public class MetricRecord {
    private String id;
    private String userId;
    private String mainMetric;
    private String subMetric;
    private String metricItemJson;
    private String creator;
    private String modifier;
}
