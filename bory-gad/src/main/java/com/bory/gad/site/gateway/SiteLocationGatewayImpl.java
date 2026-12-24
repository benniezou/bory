package com.bory.gad.site.gateway;

import org.springframework.stereotype.Component;

import com.bory.gad.site.domain.Site;
import com.bory.gad.site.mapper.SiteMapper;

/**
 * 业务地点校验适配器：以地点主档（site）为准。
 */
@Component
public class SiteLocationGatewayImpl implements SiteLocationGateway {

    private static final String STATUS_ENABLED = "ENABLED";

    private static final String DEL_FLAG_DELETED = "2";

    private final SiteMapper siteMapper;

    public SiteLocationGatewayImpl(SiteMapper siteMapper) {
        this.siteMapper = siteMapper;
    }

    @Override
    public LocationValidationResult validateForBusiness( Long locationId) {
        if (locationId == null) {
            return LocationValidationResult.invalid("地点ID不能为空");
        }
        Site site = siteMapper.selectById(locationId);
        if (site == null || DEL_FLAG_DELETED.equals(site.getDelFlag())) {
            return LocationValidationResult.invalid("地点不存在或已删除");
        }
        if (!STATUS_ENABLED.equals(site.getStatus())) {
            return LocationValidationResult.invalid("地点已停用");
        }
        LocationValidationResult result = new LocationValidationResult();
        result.setValid(true);
        result.setLocationName(site.getSiteName());
        result.setFullPath(SiteLocationSupport.fullPath(siteMapper, site));
        result.setStatus(site.getStatus());
        result.setDomainCode(site.getDomainCode());
        result.setPrimaryUsage(site.getPrimaryUsage());
        result.setLocationType(site.getLocationType());
        return result;
    }
}
