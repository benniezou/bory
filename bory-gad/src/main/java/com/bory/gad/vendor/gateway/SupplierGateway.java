package com.bory.gad.vendor.gateway;

/**
 * GAD 访问供应商主数据的端口。
 *
 * <p>实现必须由供应商模块提供（公开接口或适配器），GAD 不得直接读 supplier 相关表。
 *
 * <p><b>当前没有任何实现</b>：源码树里没有供应商模块的公开接口，
 * 因此服务层用 ObjectProvider 取实现，取不到就 fail-closed ——
 * 新建/修改服务商档案会被拒绝并给出明确提示，而不是存一份快照字段为空的假档案。
 */
public interface SupplierGateway {

    /**
     * 按供应商 ID 取快照，并校验其属于指定公司。
     *
     * @return 供应商不存在、不属于该公司或已停用时返回 null，由调用方决定拒绝话术
     */
    SupplierSnapshot getSupplier(Long companyId, Long supplierId);

    /**
     * 按供应商 + 联系人 ID 取联系人快照。
     *
     * @return 联系人不属于该供应商或已停用时返回 null
     */
    SupplierContactSnapshot getContact(Long companyId, Long supplierId, Long contactId);
}
