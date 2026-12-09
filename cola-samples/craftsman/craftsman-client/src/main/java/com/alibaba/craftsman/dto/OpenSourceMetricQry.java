package com.alibaba.craftsman.dto;

import com.alibaba.cola.dto.Query;
import lombok.Data;

@Data
public class OpenSourceMetricQry extends Query {

    private String ownerId;
}
