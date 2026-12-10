package com.alibaba.craftsman.domain.domainservice;


import com.alibaba.cola.exception.BizException;
import com.alibaba.craftsman.domain.user.UserProfile;
import com.alibaba.craftsman.domain.valueobject.MetricRecord;

public class MetricDeleteService {
    public void isOperatorLegal(MetricRecord metricRecord, UserProfile operator, UserProfile metricOwner) {
        String metricOwnerId = metricRecord.getUserId();
        if ("y".equalsIgnoreCase(operator.getIsManager()) && operator.getDep() != null && !operator.getDep().trim().isEmpty() && operator.getDep().equals(metricOwner.getDep())) {
            return;
        }
        if (metricOwnerId != null && metricOwnerId.equals(operator.getUserId())) {
            return;
        }
        throw new BizException("操作人无权限");
    }

}
