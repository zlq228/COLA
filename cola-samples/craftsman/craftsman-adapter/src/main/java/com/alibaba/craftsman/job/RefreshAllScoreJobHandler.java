package com.alibaba.craftsman.job;

import com.alibaba.cola.dto.SingleResponse;
import com.alibaba.craftsman.api.UserProfileServiceI;
import com.alibaba.craftsman.dto.RefreshAllScoreCmd;
import com.alibaba.craftsman.dto.clientobject.RefreshAllScoreCO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;

@Slf4j
@Component
public class RefreshAllScoreJobHandler {
    @Resource
    private UserProfileServiceI userProfileService;

    @Value("${craftsman.job.score-refresh.batch-size:200}")
    private Integer batchSize = 200;

    /**
     * 每天凌晨2点刷新所有员工分数
     */
    @Scheduled(cron = "${craftsman.job.score-refresh.cron:0 0 2 * * ?}")
    public void execute() {
        log.info("开始执行刷新所有员工分数定时任务");
        RefreshAllScoreCmd cmd = new RefreshAllScoreCmd();
        cmd.setBatchSize(batchSize);
        SingleResponse<RefreshAllScoreCO> response = userProfileService.refreshAllScore(cmd);
        if (response == null || !response.isSuccess() || response.getData() == null) {
            log.error("刷新所有员工分数定时任务执行失败，errCode={}, errMessage={}",
                    response != null ? response.getErrCode() : null,
                    response != null ? response.getErrMessage() : null);
            return;
        }
        RefreshAllScoreCO summary = response.getData();
        log.info("刷新所有员工分数定时任务执行完成：totalCount={}, successCount={}, failCount={}",
                    summary.getTotalCount(), summary.getSuccessCount(), summary.getFailCount());
        if (summary.getFailCount() > 0) {
            log.warn("存在没刷新成功的得分，请及时排查，failedUserIds={}", summary.getFailedUserIds());
        }
    }
}
