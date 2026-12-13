package com.alibaba.craftsman.dto.domainevent;

import lombok.Data;

@Data
public class MetricItemDeletedEvent {
    private String id;

    private String userId;

    private String mainMetricType;

    private String operator;
}
