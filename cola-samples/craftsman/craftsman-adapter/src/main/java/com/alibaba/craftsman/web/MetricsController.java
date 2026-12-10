package com.alibaba.craftsman.web;

import com.alibaba.cola.dto.MultiResponse;
import com.alibaba.cola.dto.Response;
import com.alibaba.craftsman.api.MetricsServiceI;
import com.alibaba.craftsman.dto.*;
import com.alibaba.craftsman.dto.clientobject.ATAMetricCO;
import com.alibaba.craftsman.dto.clientobject.OpenSourceMetricCO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;

@RestController
public class MetricsController {

    @Autowired
    private MetricsServiceI metricsService;

    @GetMapping(value = "/metrics/ata")
    public MultiResponse<ATAMetricCO> listATAMetrics(@RequestParam String ownerId){
        ATAMetricQry ataMetricQry = new ATAMetricQry();
        ataMetricQry.setOwnerId(ownerId);
        return metricsService.listATAMetrics(ataMetricQry);
    }

    @PostMapping(value = "/metrics/ata")
    public Response addATAMetric(@RequestBody ATAMetricAddCmd ataMetricAddCmd){
        return metricsService.addATAMetric(ataMetricAddCmd);
    }

    @PostMapping(value = "/metrics/opensource")
    public Response addOpenSourceMetric(@RequestBody @Valid OpenSourceMetricAddCmd opensourceMetricAddCmd){
        return metricsService.addOpenSourceMetric(opensourceMetricAddCmd);
    }

    @GetMapping(value = "/metrics/opensource")
    public MultiResponse<OpenSourceMetricCO> listOpenSourceMetrics(@RequestParam String ownerId){
        OpenSourceMetricQry openSourceMetricQry = new OpenSourceMetricQry();
        openSourceMetricQry.setOwnerId(ownerId);
        return metricsService.listOpenSourceMetrics(openSourceMetricQry);
    }

    @DeleteMapping(value = "/metrics/{metricId}")
    public Response deleteMetric(
            @PathVariable("metricId") String metricId,
            @RequestHeader(value = "X-Operator-Id", required = false) String operatorId) {
        MetricDeleteCmd metricDeleteCmd = new MetricDeleteCmd();
        metricDeleteCmd.setMetricId(metricId);
        metricDeleteCmd.setOperater(operatorId);
        return metricsService.deleteMetric(metricDeleteCmd);
    }

    }
