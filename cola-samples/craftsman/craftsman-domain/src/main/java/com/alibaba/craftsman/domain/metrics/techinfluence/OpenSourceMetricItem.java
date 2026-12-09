package com.alibaba.craftsman.domain.metrics.techinfluence;

import com.alibaba.cola.exception.BizException;
import com.alibaba.craftsman.domain.valueobject.RepoUrl;
import com.alibaba.craftsman.domain.metrics.MetricItem;
import com.alibaba.fastjson.JSON;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;

import static com.alibaba.craftsman.domain.metrics.techinfluence.OpenSourceRoleEnum.fromOpenSourceRole;

@Data
@Slf4j
public class OpenSourceMetricItem extends MetricItem {

    private String ownerId; // 指标归属员工 ID

    private String repoName; // 开源仓库名称

    private RepoUrl repoUrl; // 开源仓库链接

    private long starCount; // 仓库当前 Star 数

    private OpenSourceRoleEnum role; // 贡献角色( OWNER / CORE / CONTRIBUTOR )

    private static int STAR_STEP_SIZE = 100;
    private static double BASIC_SCORE = 0.0;

    public OpenSourceMetricItem(){}

    public OpenSourceMetricItem(String ownerId, String repoName, String repoUrl, long starCount, String role) {
        if (starCount < 0) {
            throw new BizException("Star 数量不能小于 0");
        }
        this.ownerId = ownerId;
        this.repoName = repoName;
        this.repoUrl = RepoUrl.of(repoUrl);
        this.starCount = starCount;
        this.role = fromOpenSourceRole(role);
    }

    public static OpenSourceMetricItem valueOf(String json){
        return JSON.parseObject(json, OpenSourceMetricItem.class);
    }

//    // 废弃
//    public static void checkRepoUrl(String repoUrl) {
//
//        throw new BizException("非法 repoUrl");
//    }

//    // 废弃
//    public static void checkstarCount(long starCount) {
//        if (starCount < 0) {
//            throw new BizException("非法 starCount");
//        }
//    }

    @Override
    public double calculateScore() {
        log.debug("calculate score for : " + this);
        double score = BASIC_SCORE;
        score = addScoreByStarCount(score);
        score = addScoreByRole(score);
        log.debug("calculated score is : " + score);
        return Math.min(score, 10.0);
    }

    private double addScoreByStarCount(double score) {
        score += (double) starCount / STAR_STEP_SIZE;
        return score;
    }

    private double addScoreByRole(double score) {
        score *= role.getCoefficient();
        return score;
    }
}
