package com.bory.gad.vendor.gateway;

import java.util.List;

/**
 * GAD 服务商访问地点主档（site）的端口（服务区域）。
 *
 * <p>与办公场所的 OfficeSiteLocationGateway 分开定义：两者校验语义不同
 * （办公场所要求「一个地点只能建一份档案」，服务商要求「一个地点可被多个服务商覆盖」），
 * 合并成一个端口会把两套规则搅在一起。
 *
 * <p>实现由地点主档适配器 {@code SiteVendorLocationGateway} 提供，GAD 不直接读 site 表。
 * 端口缺失时服务层 fail-closed。
 */
public interface VendorLocationGateway {

    /**
     * 批量取地点快照。
     *
     * <p>调用方必须校验返回条数与入参 ID 集合大小一致：
     * 少一条就说明有地点不存在、已停用或不属于当前公司，不能只保存存在的那几条。
     */
    List<VendorLocationSnapshot> listLocations(Long companyId, List<Long> locationIds);
}
