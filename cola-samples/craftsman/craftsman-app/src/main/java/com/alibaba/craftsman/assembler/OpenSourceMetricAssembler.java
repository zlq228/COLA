package com.alibaba.craftsman.assembler;

import com.alibaba.craftsman.domain.metrics.techinfluence.OpenSourceMetricItem;
import com.alibaba.craftsman.dto.clientobject.OpenSourceMetricCO;

public class OpenSourceMetricAssembler {

    public static OpenSourceMetricCO toCO(String ownerId, OpenSourceMetricItem item) {
        OpenSourceMetricCO co = new OpenSourceMetricCO();
        co.setOwnerId(ownerId);
        co.setRepoName(item.getRepoName());
        co.setRepoUrl(item.getRepoUrl().getValue());
        co.setStarCount(item.getStarCount());
        co.setRole(item.getRole().name());
        co.setRoleDesc(item.getRole().getDesc());
        co.setScore(item.calculateScore());
        return co;
    }
}
