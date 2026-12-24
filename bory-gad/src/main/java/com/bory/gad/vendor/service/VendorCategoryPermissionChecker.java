package com.bory.gad.vendor.service;

import com.bory.common.exception.ServiceException;
import com.bory.gad.vendor.constants.VendorCategoryPermissions;
import com.bory.gad.vendor.gateway.VendorActionPermissionGateway;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.util.Set;

/**
 * 分类写操作的权限校验（fail-closed）。
 *
 * <p>写操作前校验动作权限码：
 * <ol>
 *   <li>动作权限码：新增/修改/启停/删除各一位；</li>
 * </ol>
 *
 * <p><b>写路径在权限网关缺失时直接拒绝。</b>
 */
@Service
public class VendorCategoryPermissionChecker {

    private final ObjectProvider<VendorActionPermissionGateway> actionPermissionProvider;

    public VendorCategoryPermissionChecker(
            ObjectProvider<VendorActionPermissionGateway> actionPermissionProvider) {
        this.actionPermissionProvider = actionPermissionProvider;
    }

    /**
     * @param actionPermission  本次动作要求的权限码（ADD/EDIT/ENABLE/DISABLE/DELETE）
     */
    public void assertCanManage( String actionPermission) {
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
    }
}
