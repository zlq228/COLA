package com.alibaba.craftsman.domain.metrics.techinfluence;

import com.alibaba.cola.exception.BizException;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum OpenSourceRoleEnum {
    OWNER("项目发起人", 1.5),
    CORE("核心维护者", 1.5),
    CONTRIBUTOR("普通贡献者", 1.0);

    private final String desc;
    private final double coefficient;

    public static OpenSourceRoleEnum fromOpenSourceRole(String role) {
        for (OpenSourceRoleEnum openSourceRoleEnum : OpenSourceRoleEnum.values()) {
            if (openSourceRoleEnum.name().equalsIgnoreCase(role)) {
                return openSourceRoleEnum;
            }
        }
        throw  new BizException("不存在的角色");
    }
}
