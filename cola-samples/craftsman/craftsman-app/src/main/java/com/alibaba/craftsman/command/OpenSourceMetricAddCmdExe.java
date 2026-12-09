package com.alibaba.craftsman.command;

import com.alibaba.cola.dto.Response;
import com.alibaba.craftsman.domain.gateway.MetricGateway;
import com.alibaba.craftsman.domain.metrics.techinfluence.InfluenceMetric;
import com.alibaba.craftsman.domain.metrics.techinfluence.OpenSourceMetric;
import com.alibaba.craftsman.domain.metrics.techinfluence.OpenSourceMetricItem;
import com.alibaba.craftsman.domain.user.UserProfile;
import com.alibaba.craftsman.dto.OpenSourceMetricAddCmd;
import com.alibaba.craftsman.dto.clientobject.OpenSourceMetricCO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class OpenSourceMetricAddCmdExe {

    @Autowired
    private MetricGateway metricGateway;

    public Response execute(OpenSourceMetricAddCmd cmd) {
        OpenSourceMetricCO co = cmd.getOpenSourceMetricCO();
        OpenSourceMetricItem openSourceMetricItem = new OpenSourceMetricItem(
                co.getOwnerId(),
                co.getRepoName(),
                co.getRepoUrl(),
                co.getStarCount(),
                co.getRole()
        );
        openSourceMetricItem.setSubMetric(new OpenSourceMetric(
                new InfluenceMetric(new UserProfile(co.getOwnerId()))
        ));
        metricGateway.save(openSourceMetricItem);
        return Response.buildSuccess();
    }
}
