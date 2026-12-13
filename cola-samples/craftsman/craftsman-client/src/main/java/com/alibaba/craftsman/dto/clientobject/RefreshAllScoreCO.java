package com.alibaba.craftsman.dto.clientobject;

import lombok.Data;

import java.util.List;

@Data
public class RefreshAllScoreCO {
    private int totalCount;

    private int successCount;

    private int failCount;

    private List<String> failedUserIds;
}
