package com.alibaba.craftsman.command;

import com.alibaba.cola.dto.Response;
import com.alibaba.craftsman.domain.domainservice.MetricDeleteService;
import com.alibaba.craftsman.domain.gateway.MetricGateway;
import com.alibaba.craftsman.dto.MetricDeleteCmd;
import com.alibaba.craftsman.validator.MetricDeleteContext;
import com.alibaba.craftsman.validator.MetricDeleteValidator;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;

/**
 * MetricDeleteCmdExe
 *
 * @author Frank Zhang
 * @date 2019-03-04 3:01 PM
 */
@Component
public class MetricDeleteCmdExe{

    @Resource
    private MetricGateway metricGateway;
    @Resource
    private MetricDeleteValidator metricDeleteValidator;
//    @Resource
//    private MetricDeleteService metricDeleteService;

    private final MetricDeleteService metricDeleteService = new MetricDeleteService();

    public Response execute(MetricDeleteCmd cmd) {
        MetricDeleteContext metricDeleteContext = metricDeleteValidator.checkValidMetricDeleteCmd(cmd);
        metricDeleteService.isOperatorLegal(metricDeleteContext.getMetricRecord(), metricDeleteContext.getOperator(), metricDeleteContext.getMetricOwner());
        metricGateway.delete(metricDeleteContext.getMetricRecord().getId(), metricDeleteContext.getOperator().getUserId());

        return Response.buildSuccess();
    }


}
