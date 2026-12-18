package com.bory.gad.site.gateway;

import org.springframework.stereotype.Component;

import com.bory.gad.site.domain.Site;
import com.bory.gad.site.mapper.SiteMapper;
import com.bory.gad.site.office.gateway.LocationValidationResult;
import com.bory.gad.site.office.gateway.OfficeSiteLocationGateway;

/**
 * 办公场所的地点校验适配器：以现有 site 地点主档为准。
 *
 * <p>site 表没有 company_id，companyId 参数保留只为端口兼容，公司隔离由 gad_office_site 承担。
 */
@Component
public class SiteOfficeLocationGateway implements OfficeSiteLocationGateway {

    private static final String STATUS_ENABLED = "ENABLED";

    private static final String DEL_FLAG_DELETED = "2";

    private final SiteMapper siteMapper;

    public SiteOfficeLocationGateway(SiteMapper siteMapper) {
        this.siteMapper = siteMapper;
    }

    @Override
    public LocationValidationResult validateForBusiness(Long companyId, Long locationId) {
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
