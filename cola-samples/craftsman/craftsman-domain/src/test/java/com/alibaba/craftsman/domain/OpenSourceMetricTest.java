package com.alibaba.craftsman.domain;

import com.alibaba.cola.exception.BizException;
import com.alibaba.craftsman.domain.valueobject.RepoUrl;
import com.alibaba.craftsman.domain.metrics.techinfluence.InfluenceMetric;
import com.alibaba.craftsman.domain.metrics.techinfluence.OpenSourceMetric;
import com.alibaba.craftsman.domain.metrics.techinfluence.OpenSourceMetricItem;
import com.alibaba.craftsman.domain.metrics.techinfluence.OpenSourceRoleEnum;
import com.alibaba.craftsman.domain.metrics.weight.DevWeight;
import com.alibaba.craftsman.domain.user.UserProfile;
import org.junit.Assert;
import org.junit.Test;

/**
 * 开源项目贡献指标（OpenSourceMetric）领域层纯内存单元测试
 */
public class OpenSourceMetricTest {

    @Test
    public void testContributorScore() {
        OpenSourceMetricItem item = new OpenSourceMetricItem(
                "zhangsan", "alibaba/COLA", "https://github.com/alibaba/COLA", 250, "CONTRIBUTOR");
        Assert.assertEquals(2.5, item.calculateScore(), 0.01);
    }

    @Test
    public void testCoreAndZeroStarScore() {
        OpenSourceMetricItem coreItem = new OpenSourceMetricItem(
                "zhangsan", "alibaba/COLA", "https://github.com/alibaba/COLA", 250, "CORE");
        Assert.assertEquals(3.75, coreItem.calculateScore(), 0.01);

        OpenSourceMetricItem zeroItem = new OpenSourceMetricItem(
                "zhangsan", "org/demo", "https://gitee.com/org/demo", 0, "OWNER");
        Assert.assertEquals(0.0, zeroItem.calculateScore(), 0.01);
    }

    @Test
    public void testScoreCapAtTen() {
        OpenSourceMetricItem ownerItem = new OpenSourceMetricItem(
                "zhangsan", "alibaba/COLA", "https://github.com/alibaba/COLA", 1000, "OWNER");
        // 1000 / 100 * 1.5 = 15.0，单仓库封顶 10.0
        Assert.assertEquals(10.0, ownerItem.calculateScore(), 0.01);
    }

    @Test(expected = BizException.class)
    public void testNegativeStarShouldThrowBizException() {
        new OpenSourceMetricItem(
                "zhangsan", "alibaba/COLA", "https://github.com/alibaba/COLA", -1, "CORE");
    }

    @Test(expected = BizException.class)
    public void testInvalidRoleShouldThrowBizException() {
        new OpenSourceMetricItem(
                "zhangsan", "alibaba/COLA", "https://github.com/alibaba/COLA", 100, "UNKNOWN");
    }

    @Test
    public void testRepoUrlValidationAndEquality() {
        RepoUrl github1 = RepoUrl.of("https://github.com/alibaba/COLA");
        RepoUrl github2 = RepoUrl.of("  https://github.com/alibaba/COLA  ");
        RepoUrl gitee = RepoUrl.of("https://gitee.com/org/demo");

        Assert.assertEquals("https://github.com/alibaba/COLA", github1.getValue());
        Assert.assertEquals("https://gitee.com/org/demo", gitee.getValue());
        // 值对象靠值判等
        Assert.assertEquals(github1, github2);
    }

    @Test(expected = BizException.class)
    public void testInvalidRepoUrlPrefixShouldThrowBizException() {
        RepoUrl.of("http://evil.com/abc");
    }

    @Test(expected = BizException.class)
    public void testEmptyRepoPathShouldThrowBizException() {
        RepoUrl.of("https://github.com/");
    }

    @Test
    public void testJsonRoundTrip() {
        OpenSourceMetricItem item = new OpenSourceMetricItem(
                "zhangsan", "alibaba/COLA", "https://github.com/alibaba/COLA", 250, "CORE");
        item.setSubMetric(new OpenSourceMetric(new InfluenceMetric(new UserProfile("zhangsan"))));

        String json = item.toJsonString();
        OpenSourceMetricItem restored = OpenSourceMetricItem.valueOf(json);

        Assert.assertNotNull(restored);
        Assert.assertEquals("zhangsan", restored.getOwnerId());
        Assert.assertEquals("alibaba/COLA", restored.getRepoName());
        Assert.assertNotNull("反序列化后 repoUrl 不能为 null", restored.getRepoUrl());
        Assert.assertEquals("https://github.com/alibaba/COLA", restored.getRepoUrl().getValue());
        Assert.assertEquals(250L, restored.getStarCount());
        Assert.assertEquals(OpenSourceRoleEnum.CORE, restored.getRole());
        Assert.assertEquals(3.75, restored.calculateScore(), 0.01);
    }

    @Test
    public void testInfluenceMetricWithOpenSource() {
        UserProfile userProfile = new UserProfile("zhangsan");
        userProfile.setWeight(DevWeight.singleton);
        InfluenceMetric influenceMetric = new InfluenceMetric(userProfile);

        OpenSourceMetric openSourceMetric = new OpenSourceMetric(influenceMetric);
        openSourceMetric.addMetricItem(new OpenSourceMetricItem(
                "zhangsan", "alibaba/COLA", "https://github.com/alibaba/COLA", 250, "CORE"));
        openSourceMetric.addMetricItem(new OpenSourceMetricItem(
                "zhangsan", "org/big-repo", "https://gitee.com/org/big-repo", 1200, "OWNER"));

        // 3.75 + 10.0 = 13.75
        Assert.assertEquals(13.75, openSourceMetric.calculateScore(), 0.01);
        Assert.assertEquals(13.75, influenceMetric.calculateScore(), 0.01);
    }
}
