package com.alibaba.craftsman.dto;

import lombok.Data;

@Data
public class RefreshAllScoreCmd extends CommonCommand{
    private Integer batchSize;
}
