package com.bory.gad.site.gateway;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.bory.gad.vendor.gateway.VendorLocationGateway;
import com.bory.gad.vendor.gateway.VendorLocationSnapshot;
import com.bory.gad.site.domain.Site;
import com.bory.gad.site.mapper.SiteMapper;

/**
 * 服务商服务区域的地点适配器：以现有 site 地点主档为准。
 *
 * <p>site 表没有 company_id，companyId 参数保留只为端口兼容；
 * 缺失/已删除的地点不返回快照，由服务层按条数校验拒绝。
 */
@Component
public class SiteVendorLocationGateway implements VendorLocationGateway {

    private static final String STATUS_ENABLED = "ENABLED";

    private static final String DEL_FLAG_DELETED = "2";

    private final SiteMapper siteMapper;

    public SiteVendorLocationGateway(SiteMapper siteMapper) {
        this.siteMapper = siteMapper;
    }

    @Override
    public List<VendorLocationSnapshot> listLocations(Long companyId, List<Long> locationIds) {
        List<VendorLocationSnapshot> snapshots = new ArrayList<VendorLocationSnapshot>();
        if (locationIds == null || locationIds.isEmpty()) {
            return snapshots;
        }
        Set<Long> distinctIds = new LinkedHashSet<Long>(locationIds);
        List<Site> sites = siteMapper.selectBatchIds(distinctIds);
        Map<Long, Site> siteById = new HashMap<Long, Site>();
        if (sites != null) {
            for (Site site : sites) {
                siteById.put(site.getId(), site);
            }
        }
        for (Long locationId : distinctIds) {
            Site site = siteById.get(locationId);
            if (site == null || DEL_FLAG_DELETED.equals(site.getDelFlag())) {
                continue;
            }
            VendorLocationSnapshot snapshot = new VendorLocationSnapshot();
            snapshot.setLocationId(site.getId());
            snapshot.setLocationCode(site.getSiteCode());
            snapshot.setLocationName(site.getSiteName());
            snapshot.setLocationPath(SiteLocationSupport.fullPath(siteMapper, site));
            snapshot.setActive(STATUS_ENABLED.equals(site.getStatus()));
            snapshots.add(snapshot);
        }
        return snapshots;
    }
}
