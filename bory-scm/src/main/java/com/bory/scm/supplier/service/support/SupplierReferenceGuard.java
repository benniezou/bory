package com.bory.scm.supplier.service.support;

import java.util.Collection;
import java.util.List;

/**
 * 供应商删除前业务引用校验端口。
 * <p>
 * 供应商归属 SCM，采购订单、采购协议、供货关系/价格归属其他模块（当前为 bory-erp 采购域），
 * 由引用方实现本端口，供 {@code SupplierServiceImpl} 在删除前汇总阻断原因。
 * </p>
 *
 * @author bory
 * @date 2026-12-22
 */
public interface SupplierReferenceGuard
{
    /**
     * 汇总阻止删除供应商的业务引用原因（如“未完结采购订单 2 张”）。
     *
     * @param supplierIds 待删除的供应商 ID 集合
     * @return 阻断原因列表；空列表表示无业务引用，允许删除
     */
    List<String> findBlockingReferences(Collection<Long> supplierIds);
}
