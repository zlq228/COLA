package com.alibaba.craftsman.dto.clientobject;

import lombok.Data;

import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;

@Data
public class OpenSourceMetricCO {

    @NotEmpty(message = "员工ID不得为空")
    private String ownerId;

    @NotEmpty(message = "开源仓库不得为空")
    private String repoName;

    @NotEmpty(message = "开源仓库链接不得为空")
    private String repoUrl;

    @NotNull(message = "Star数不得为空")
    private Long starCount;

    @NotEmpty(message = "角色不得为空")
    private String role;

    private String roleDesc;

    private Double score;

}
