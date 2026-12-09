package com.alibaba.craftsman.domain.valueobject;

import com.alibaba.cola.exception.BizException;
import com.alibaba.fastjson.annotation.JSONCreator;
import com.alibaba.fastjson.annotation.JSONField;
import lombok.EqualsAndHashCode;
import lombok.Getter;

@Getter
@EqualsAndHashCode
public final class RepoUrl {
    private static final String GITHUB_PREFIX = "https://github.com/";

    private static final String GITEE_PREFIX = "https://gitee.com/";

    private final String value;

    private RepoUrl(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new BizException("开源仓库链接不能为空");
        }
        String trimmed = value.trim();
        if (!trimmed.startsWith(GITHUB_PREFIX) && !trimmed.startsWith(GITEE_PREFIX)) {
            throw new BizException("开源仓库链接不合法，仅支持https://github.com/或https://gitee.com/开头");
        }
        if ((trimmed.startsWith(GITHUB_PREFIX) && trimmed.length() <= GITHUB_PREFIX.length())
            || (trimmed.startsWith(GITEE_PREFIX) && trimmed.length() <= GITEE_PREFIX.length())) {
            throw new BizException("仓库路径为空");
        }
        this.value = trimmed;
    }

    @JSONCreator
    public static RepoUrl of(@JSONField(name = "value") String value) {
        return new RepoUrl(value);
    }
}
