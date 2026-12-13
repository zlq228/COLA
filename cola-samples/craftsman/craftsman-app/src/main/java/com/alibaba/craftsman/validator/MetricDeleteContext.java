package com.alibaba.craftsman.validator;

import com.alibaba.craftsman.domain.user.UserProfile;
import com.alibaba.craftsman.domain.valueobject.MetricRecord;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class MetricDeleteContext {
    private final MetricRecord metricRecord;
    private final UserProfile operator;
    private final UserProfile metricOwner;
}
