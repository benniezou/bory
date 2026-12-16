package com.bory.gad.site.office.gateway;

/**
 * GAD 办公场所访问地点主档（site）的端口。
 *
 * <p>实现由地点主档适配器 {@code SiteOfficeLocationGateway} 提供，GAD 不直接查询 site 表。
 * 端口缺失时办公场所的新建/启用会被应用服务拒绝，这是有意的 fail-closed。
 */
public interface OfficeSiteLocationGateway {

    LocationValidationResult validateForBusiness(Long companyId, Long locationId);
}
