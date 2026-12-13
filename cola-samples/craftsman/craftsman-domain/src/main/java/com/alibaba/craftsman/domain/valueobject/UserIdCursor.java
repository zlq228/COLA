package com.alibaba.craftsman.domain.valueobject;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class UserIdCursor {
    private final Long id;
    private final String userId;
}
