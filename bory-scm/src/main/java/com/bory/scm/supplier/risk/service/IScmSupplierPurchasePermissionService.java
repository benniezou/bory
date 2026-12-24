package com.bory.scm.supplier.risk.service;

import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.PurchasePermissionRequest;
import com.bory.scm.supplier.risk.vo.ScmSupplierRiskVOs.PurchasePermissionVO;

public interface IScmSupplierPurchasePermissionService
{
    PurchasePermissionVO checkPurchasePermission(PurchasePermissionRequest request);
}
