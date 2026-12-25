package com.bory.gad.site.service;

/**
 * 地点业务引用守卫（SPI）
 * <p>
 * 地点（车间/仓库/库区/库位）删除或停用前，需要检查库存余额与生产单据引用。
 * 引用查询分布在各业务模块（bory-erp / bory-mes），而 bory-gad 不反向依赖业务模块，
 * 因此由各业务模块实现本接口并注册为 Spring Bean，地点服务注入全部实现逐个询问。
 * </p>
 *
 * @author bory
 * @date 2026-12-12
 */
public interface SiteReferenceGuard
{
    /**
     * 检查地点是否存在业务引用
     *
     * @param siteId 地点 ID
     * @return 存在引用时返回阻断原因（面向用户展示）；无引用返回 null
     */
    String blockingReason(Long siteId);

    /**
     * 结构化引用明细（供地点详情「业务引用」页签展示）；默认空列表，由实现按需覆盖。
     */
    default java.util.List<com.bory.gad.site.domain.vo.SiteReferenceItem> references(Long siteId)
    {
        return java.util.Collections.emptyList();
    }
}
