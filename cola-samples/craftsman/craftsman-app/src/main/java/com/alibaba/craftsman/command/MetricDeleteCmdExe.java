package com.alibaba.craftsman.command;

import com.alibaba.cola.dto.Response;
import com.alibaba.craftsman.common.event.DomainEventPublisher;
import com.alibaba.craftsman.domain.domainservice.MetricPermissionDomainService;
import com.alibaba.craftsman.domain.gateway.MetricGateway;
import com.alibaba.craftsman.dto.MetricDeleteCmd;
import com.alibaba.craftsman.dto.domainevent.MetricItemDeletedEvent;
import com.alibaba.craftsman.validator.MetricDeleteContext;
import com.alibaba.craftsman.validator.MetricDeleteValidator;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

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
    @Resource
    private DomainEventPublisher domainEventPublisher;

    private final MetricPermissionDomainService metricPermissionDomainService = new MetricPermissionDomainService();

    @Transactional(rollbackFor = Exception.class)
    public Response execute(MetricDeleteCmd cmd) {
        MetricDeleteContext metricDeleteContext = metricDeleteValidator.validateAndLoad(cmd);
        metricPermissionDomainService.checkDeletePermission(metricDeleteContext.getOperator(), metricDeleteContext.getMetricOwner());
        metricGateway.delete(metricDeleteContext.getMetricRecord().getId(), metricDeleteContext.getOperator().getUserId());

        MetricItemDeletedEvent metricItemDeletedEvent = new MetricItemDeletedEvent();
        metricItemDeletedEvent.setId(cmd.getMetricId().trim());
        metricItemDeletedEvent.setUserId(metricDeleteContext.getMetricOwner().getUserId());
        metricItemDeletedEvent.setMainMetricType(metricDeleteContext.getMetricRecord().getMainMetric());
        metricItemDeletedEvent.setOperator(metricDeleteContext.getOperator().getUserId());
        domainEventPublisher.publish(metricItemDeletedEvent);
        return Response.buildSuccess();
    }


}
