package com.bory.gad.vendor.service;

import com.bory.common.exception.ServiceException;
import com.bory.gad.vendor.constants.VendorCategoryPermissions;
import com.bory.gad.vendor.gateway.DataPermissionGateway;
import com.bory.gad.vendor.gateway.VendorActionPermissionGateway;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.util.Set;

/**
 * 分类写操作的权限校验（fail-closed）。
 *
 * <p>三层，缺一层就不是「管理权限」：
 * <ol>
 *   <li>动作权限码：新增/修改/启停/删除各一位；</li>
 *   <li>归属权限：集团级分类额外要 `group` 位——公司分类管理权限**不自动**等于集团权限；</li>
 *   <li>数据权限：公司级分类要求该公司落在当前用户的数据范围内。</li>
 * </ol>
 *
 * <p><b>读路径与写路径的容错不同</b>：读在网关缺失时退化为「只认显式传入的那一个公司」，
 * 写必须直接拒绝。读错了最多看到不该看的一屏；写错了会产生跨公司数据。
 */
@Service
public class VendorCategoryPermissionChecker {

    private final ObjectProvider<VendorActionPermissionGateway> actionPermissionProvider;

    private final ObjectProvider<DataPermissionGateway> dataPermissionProvider;

    public VendorCategoryPermissionChecker(
            ObjectProvider<VendorActionPermissionGateway> actionPermissionProvider,
            ObjectProvider<DataPermissionGateway> dataPermissionProvider) {
        this.actionPermissionProvider = actionPermissionProvider;
        this.dataPermissionProvider = dataPermissionProvider;
    }

    /**
     * @param companyId         目标分类归属：null = 集团级，非空 = 公司级
     * @param actionPermission  本次动作要求的权限码（ADD/EDIT/ENABLE/DISABLE/DELETE）
     */
    public void assertCanManage(Long companyId, String actionPermission) {
        VendorActionPermissionGateway gateway = actionPermissionProvider.getIfAvailable();
        if (gateway == null) {
            throw new ServiceException("权限服务未接入，拒绝写入分类");
        }
        Long operatorId = VendorCategoryOperator.current().getOperatorId();
        Set<String> granted = gateway.grantedActionPermissions(operatorId);
        if (granted == null || granted.isEmpty()) {
            throw new ServiceException("没有分类管理权限");
        }
        if (!granted.contains(actionPermission)) {
            throw new ServiceException("缺少权限：" + actionPermission);
        }
        if (companyId == null) {
            if (!granted.contains(VendorCategoryPermissions.GROUP_MANAGE)) {
                throw new ServiceException("缺少集团分类管理权限："
                        + VendorCategoryPermissions.GROUP_MANAGE);
            }
            return;
        }
        assertCompanyInScope(companyId);
    }

    /** 公司必须在数据权限范围内。网关缺失一律拒绝（写路径 fail-closed）。 */
    private void assertCompanyInScope(Long companyId) {
        DataPermissionGateway gateway = dataPermissionProvider.getIfAvailable();
        if (gateway == null) {
            throw new ServiceException("数据权限服务未接入，拒绝写入公司分类");
        }
        VendorDataScope scope = gateway.getDataScope(
                VendorCategoryOperator.current().getOperatorId());
        if (scope == null) {
            throw new ServiceException("数据权限服务未返回公司范围，拒绝写入");
        }
        if (!scope.isAllCompanies() && !scope.getAllowedCompanyIds().contains(companyId)) {
            throw new ServiceException("无权管理该公司分类");
        }
    }
}
