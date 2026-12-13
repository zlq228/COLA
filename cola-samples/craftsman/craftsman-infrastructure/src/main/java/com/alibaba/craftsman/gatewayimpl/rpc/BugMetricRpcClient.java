package com.alibaba.craftsman.gatewayimpl.rpc;

import com.alibaba.cola.exception.SysException;
import com.alibaba.craftsman.gatewayimpl.rpc.dataobject.BugMetricDO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;

@Slf4j
@Component
public class BugMetricRpcClient {
    @Resource
    private BugMetricMapper bugMetricMapper;

    public BugMetricDO getByUserId(String userId) {
        try {
            BugMetricDO bugMetricDO = bugMetricMapper.getByUserId(userId);
            if (bugMetricDO == null) {
                log.error("调用外部bug指标服务返回空数据，userId={}", userId);
                throw new SysException("RPC_BUG_METRIC_EMPTY", "调用外部bug指标服务返回空数据");
            }
            return bugMetricDO;
        }catch (SysException e) {
            throw e;
        }catch (Exception e) {
            log.error("调用外部bug指标服务异常，userId={}", userId, e);
            throw new SysException("RPC_BUG_METRIC_ERROR", "调用外部bug指标服务异常", e);
        }
    }
}
