package com.alibaba.craftsman.command;

import com.alibaba.cola.dto.Response;
import com.alibaba.cola.dto.SingleResponse;
import com.alibaba.craftsman.domain.gateway.UserProfileGateway;
import com.alibaba.craftsman.domain.valueobject.UserIdCursor;
import com.alibaba.craftsman.dto.RefreshAllScoreCmd;
import com.alibaba.craftsman.dto.RefreshScoreCmd;
import com.alibaba.craftsman.dto.clientobject.RefreshAllScoreCO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

@Component
@Slf4j
public class RefreshAllScoreCmdExe {

    @Resource
    private UserProfileGateway userProfileGateway;
    @Resource
    private RefreshScoreCmdExe refreshScoreCmdExe;
    @Resource(name = "scoreRefreshExecutor")
    private Executor scoreRefreshExecutor;

    private final static int DEFAULT_BATCH_SIZE = 200;

    public SingleResponse<RefreshAllScoreCO> execute(RefreshAllScoreCmd cmd) {
        int batchSize = (cmd == null || cmd.getBatchSize() == null || cmd.getBatchSize() <= 0)
                ? DEFAULT_BATCH_SIZE : cmd.getBatchSize();

        long lastId = 0L;
        int totalCount = 0;
        int successCount = 0, failCount = 0;
        List<String> failedUserIds = new ArrayList<>();
        while (true) {
            List<UserIdCursor> batch = userProfileGateway.listUserIdsAfterId(lastId, batchSize);
            if (batch == null || batch.isEmpty()) {
                break;
            }

            List<CompletableFuture<Boolean>> futures = new ArrayList<>(batch.size());
            for (UserIdCursor userIdCursor : batch) {
                String userId = userIdCursor.getUserId();
                futures.add(CompletableFuture.supplyAsync(
                        () -> refreshSingleUser(userId), scoreRefreshExecutor
                ));
            }

            CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();
            for (int i = 0; i < batch.size(); i++) {
                totalCount++;
                if (Boolean.TRUE.equals(futures.get(i).join())) {
                    successCount++;
                }else {
                    failCount++;
                    failedUserIds.add(batch.get(i).getUserId());
                }
            }

            lastId = batch.get(batch.size()-1).getId();
            if (batch.size() < batchSize) {
                break;
            }
        }

        RefreshAllScoreCO refreshAllScoreCO = new RefreshAllScoreCO();
        refreshAllScoreCO.setTotalCount(totalCount);
        refreshAllScoreCO.setSuccessCount(successCount);
        refreshAllScoreCO.setFailCount(failCount);
        refreshAllScoreCO.setFailedUserIds(failedUserIds);
        return SingleResponse.of(refreshAllScoreCO);
    }

    private boolean refreshSingleUser(String userId) {
        try {
            RefreshScoreCmd refreshScoreCmd = new RefreshScoreCmd(userId);
            Response response = refreshScoreCmdExe.execute(refreshScoreCmd);
            if (response != null && response.isSuccess()) {
                return true;
            } else {
                log.error("刷新员工总分失败, userId={}, errCode={}, errMessage={}",
                        userId,
                        response != null ? response.getErrCode() : null,
                        response != null ? response.getErrMessage() : null);
                return false;
            }
        }catch (Exception e) {
            log.error("刷新员工总分失败, userId={}", userId, e);
            return false;
        }
    }
}
