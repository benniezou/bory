package com.bory.gad.site.gateway;

/**
 * GAD 业务访问地点主档（site）的校验端口。
 *
 * <p>实现由地点主档适配器 {@code SiteLocationGatewayImpl} 提供，业务模块不直接查询 site 表。
 * 端口缺失时调用方 fail-closed。
 */
public interface SiteLocationGateway {

    LocationValidationResult validateForBusiness( Long locationId);
}
