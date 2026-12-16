package com.bory.pm.service;

/**
 * 客户主档只读端口（项目域）
 * <p>
 * 项目创建/修改仅校验客户存在并保存编码/名称快照。实现由 bory-erp 客户域提供，
 * 以依赖反转解耦 plm → erp（material 并入 plm 后直引会成环）。
 * </p>
 *
 * @author bory
 * @date 2026-12-16
 */
public interface PmCustomerLookup
{
    /**
     * 按ID查询客户快照
     *
     * @param customerId 客户主键ID
     * @return 客户快照，不存在或已删除时返回 null
     */
    CustomerSnapshot findById(Long customerId);

    /**
     * 客户只读快照（项目侧仅需编码与名称）
     */
    record CustomerSnapshot(Long id, String customerCode, String customerName)
    {
    }
}
