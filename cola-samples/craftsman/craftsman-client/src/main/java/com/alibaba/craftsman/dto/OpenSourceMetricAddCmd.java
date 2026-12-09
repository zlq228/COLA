package com.alibaba.craftsman.dto;

import com.alibaba.craftsman.dto.clientobject.OpenSourceMetricCO;
import lombok.Data;

import javax.validation.Valid;
import javax.validation.constraints.NotNull;

@Data
public class OpenSourceMetricAddCmd {

    @Valid
    @NotNull(message = "开源指标内容不能为空")
    private OpenSourceMetricCO openSourceMetricCO;
}
