package com.alibaba.craftsman.domain;

import com.alibaba.cola.exception.BizException;
import com.alibaba.craftsman.domain.domainservice.MetricPermissionDomainService;
import com.alibaba.craftsman.domain.user.UserProfile;
import org.junit.Test;

/**
 * 指标删除权限校验领域服务（MetricPermissionDomainService）纯内存单元测试
 */
public class MetricPermissionDomainServiceTest {

    private final MetricPermissionDomainService domainService = new MetricPermissionDomainService();

    private UserProfile buildUser(String userId, String dep, String isManager) {
        UserProfile profile = new UserProfile(userId);
        profile.setDep(dep);
        profile.setIsManager(isManager);
        return profile;
    }

    @Test
    public void testOwnerCanDeleteOwnMetric() {
        UserProfile zhangsan = buildUser("zhangsan", "技术部", "n");
        domainService.checkDeletePermission(zhangsan, zhangsan);
    }

    @Test
    public void testSameDepManagerLowercaseYCanDeleteSubordinateMetric() {
        UserProfile manager = buildUser("wangwu", "技术部", "y");
        UserProfile subordinate = buildUser("zhangsan", "技术部", "n");
        domainService.checkDeletePermission(manager, subordinate);
    }

    @Test
    public void testSameDepManagerUppercaseYCanDeleteSubordinateMetric() {
        UserProfile manager = buildUser("wangwu", "技术部", "Y");
        UserProfile subordinate = buildUser("zhangsan", "技术部", "n");
        domainService.checkDeletePermission(manager, subordinate);
    }

    @Test(expected = BizException.class)
    public void testSameDepNonManagerShouldThrowBizException() {
        UserProfile colleague = buildUser("lisi", "技术部", "n");
        UserProfile owner = buildUser("zhangsan", "技术部", "n");
        domainService.checkDeletePermission(colleague, owner);
    }

    @Test(expected = BizException.class)
    public void testCrossDepManagerShouldThrowBizException() {
        UserProfile otherDepManager = buildUser("zhaoliu", "市场部", "y");
        UserProfile owner = buildUser("zhangsan", "技术部", "n");
        domainService.checkDeletePermission(otherDepManager, owner);
    }

    @Test(expected = BizException.class)
    public void testManagerWithBlankDepShouldThrowBizException() {
        // 即使双方部门均为空串，也绝不能误判为同部门主管
        UserProfile managerNoDep = buildUser("wangwu", "   ", "y");
        UserProfile ownerNoDep = buildUser("zhangsan", "   ", "n");
        domainService.checkDeletePermission(managerNoDep, ownerNoDep);
    }
}
