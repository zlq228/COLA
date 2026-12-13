package com.alibaba.craftsman.gatewayimpl.rpc;

import com.alibaba.cola.exception.SysException;
import com.alibaba.craftsman.gatewayimpl.rpc.dataobject.AppMetricDO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@Slf4j
@Component
public class AppMetricRpcClient {
    @Resource
    private AppMetricMapper appMetricMapper;

    public List<AppMetricDO> listByUserId(String userId) {
        try {
            List<AppMetricDO> appMetricDOList = appMetricMapper.listByUserId(userId);
            if (appMetricDOList == null || appMetricDOList.isEmpty()) {
                log.warn("调用外部应用服务返回空数据，userId={}", userId);
                return Collections.emptyList();
            }
            return appMetricDOList.stream().filter(Objects::nonNull).collect(Collectors.toList());
        }catch (SysException e) {
            throw e;
        } catch (Exception e) {
            log.error("调用外部应用服务异常，userId={}", userId, e);
            throw new SysException("RPC_APP_METRIC_ERROR", "调用外部应用服务异常", e);
        }
    }
}
