package com.bory.gad.vendor.api;

/**
 * 供其他模块调用的服务商公开 API。
 *
 * <p>调用方（合同、工单、费用）只能通过本接口拿服务商信息，
 * 不得注入 VendorMapper —— 跨模块直接读表会让列变更变成全库连锁故障。
 *
 * <p><b>本阶段只有契约</b>：实现随 GAD-BE-04.4.8.4 一起提供。
 * 在那之前调用方应当能编译失败，而不是拿到一个永远返回 null 的假实现。
 */
public interface VendorApi {

    /**
     * 取服务商引用，不存在时返回 null（由调用方决定是报错还是跳过）。
     */
    VendorReference getReference(String serviceVendorId);

    /**
     * 判断该服务商当前能否被指定公司的业务使用。
     *
     * <p>返回 false 的情形：不存在、跨公司、状态不是 ACTIVE、
     * 已逻辑删除。合同有效性不在此判断范围内 —— 那需要合同模块参与。
     */
    boolean isAvailableForBusiness(String serviceVendorId, String companyId);
}
