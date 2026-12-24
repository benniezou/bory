package com.bory.purchase.service.support;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.purchase.domain.Agreement;
import com.bory.purchase.domain.PurchaseOrder;
import com.bory.purchase.domain.SupplierMaterial;
import com.bory.purchase.mapper.AgreementMapper;
import com.bory.purchase.mapper.PurchaseOrderMapper;
import com.bory.purchase.mapper.SupplierMaterialMapper;
import com.bory.scm.supplier.service.support.SupplierReferenceGuard;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 供应商删除前业务引用守卫（BORY-12-0140）：未完结订单、在途协议、供货关系（含价格）
 * 任一命中即整体阻断；历史已完成订单与已过期/已终止协议不锁定供应商。
 *
 * @author bory
 * @date 2026-12-22
 */
@Component
public class SupplierReferenceGuardImpl implements SupplierReferenceGuard
{
    /** 采购订单执行状态：待执行/部分到货（未完结） */
    private static final String PO_STATUS_WAITING = "0";

    private static final String PO_STATUS_PARTIAL = "1";

    /** 协议状态：已过期/已终止视为历史协议，不阻断删除 */
    private static final String AGREEMENT_STATUS_EXPIRED = "EXPIRED";

    private static final String AGREEMENT_STATUS_TERMINATED = "TERMINATED";

    @Autowired
    private PurchaseOrderMapper purchaseOrderMapper;

    @Autowired
    private AgreementMapper agreementMapper;

    @Autowired
    private SupplierMaterialMapper supplierMaterialMapper;

    @Override
    public List<String> findBlockingReferences(Collection<Long> supplierIds)
    {
        if (supplierIds == null || supplierIds.isEmpty())
        {
            return List.of();
        }
        List<String> reasons = new ArrayList<>(3);
        Long unfinishedOrders = purchaseOrderMapper.selectCount(new LambdaQueryWrapper<PurchaseOrder>()
                .in(PurchaseOrder::getSupplierId, supplierIds)
                .in(PurchaseOrder::getPoStatus, PO_STATUS_WAITING, PO_STATUS_PARTIAL));
        if (unfinishedOrders != null && unfinishedOrders > 0)
        {
            reasons.add(String.format("未完结采购订单 %d 张", unfinishedOrders));
        }
        Long inFlightAgreements = agreementMapper.selectCount(new LambdaQueryWrapper<Agreement>()
                .in(Agreement::getSupplierId, supplierIds)
                .notIn(Agreement::getStatus, AGREEMENT_STATUS_EXPIRED, AGREEMENT_STATUS_TERMINATED));
        if (inFlightAgreements != null && inFlightAgreements > 0)
        {
            reasons.add(String.format("未终止采购协议 %d 份", inFlightAgreements));
        }
        Long capabilities = supplierMaterialMapper.selectCount(new LambdaQueryWrapper<SupplierMaterial>()
                .in(SupplierMaterial::getSupplierId, supplierIds));
        if (capabilities != null && capabilities > 0)
        {
            reasons.add(String.format("供货关系/价格 %d 条", capabilities));
        }
        return reasons;
    }
}
