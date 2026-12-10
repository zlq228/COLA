package com.alibaba.craftsman.validator;

import com.alibaba.cola.exception.BizException;
import com.alibaba.craftsman.domain.gateway.MetricGateway;
import com.alibaba.craftsman.domain.gateway.UserProfileGateway;
import com.alibaba.craftsman.domain.user.UserProfile;
import com.alibaba.craftsman.domain.valueobject.MetricRecord;
import com.alibaba.craftsman.dto.MetricDeleteCmd;
import com.alibaba.craftsman.gatewayimpl.database.UserProfileMapper;
import com.alibaba.craftsman.gatewayimpl.database.dataobject.UserProfileDO;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;

@Component
public class MetricDeleteValidator {

    @Resource
    private UserProfileGateway userProfileGateway;
    @Resource
    private MetricGateway metricGateway;

    public MetricDeleteContext checkValidMetricDeleteCmd(MetricDeleteCmd cmd) {
        if (cmd == null || isBlank(cmd.getMetricId()) || isBlank(cmd.getOperater())) {
            throw new BizException("参数不全");
        }

        String operater = cmd.getOperater().trim();
        UserProfile operatorUserProfile = userProfileGateway.getByUserId(operater);
        if (operatorUserProfile == null) {
            throw new BizException("操作人档案不存在");
        }
        String metricId = cmd.getMetricId().trim();
        MetricRecord metricRecord = metricGateway.getById(metricId);
        if (metricRecord == null) {
            throw new BizException("操作指标不存在");
        }
        UserProfile metricUserProfile = userProfileGateway.getByUserId(metricRecord.getUserId());
        if (metricUserProfile == null) {
            throw new BizException("指标所有人档案不存在");
        }
        return new MetricDeleteContext(metricRecord, operatorUserProfile,metricUserProfile);
    }

    private boolean isBlank(String s) {
        if (s == null || s.trim().isEmpty()) {
            return true;
        }
        return false;
    }
}
