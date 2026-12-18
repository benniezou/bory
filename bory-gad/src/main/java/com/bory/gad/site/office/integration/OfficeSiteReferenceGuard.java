package com.bory.gad.site.office.integration;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.gad.site.domain.vo.SiteReferenceItem;
import com.bory.gad.site.office.domain.OfficeSite;
import com.bory.gad.site.office.mapper.OfficeSiteMapper;
import com.bory.gad.site.service.SiteReferenceGuard;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;

/**
 * 地点业务引用守卫（办公场所侧）：gad_office_site.location_id 引用即阻断。
 */
@Component
public class OfficeSiteReferenceGuard implements SiteReferenceGuard {

    private final OfficeSiteMapper officeSiteMapper;

    public OfficeSiteReferenceGuard(OfficeSiteMapper officeSiteMapper) {
        this.officeSiteMapper = officeSiteMapper;
    }

    @Override
    public String blockingReason(Long siteId) {
        long count = countByLocation(siteId);
        return count > 0 ? "办公场所档案引用" : null;
    }

    @Override
    public List<SiteReferenceItem> references(Long siteId) {
        long count = countByLocation(siteId);
        if (count <= 0) {
            return Collections.emptyList();
        }
        return Collections.singletonList(new SiteReferenceItem(
                "办公场所管理", "gad_office_site", "办公场所档案", count, "存在办公场所档案引用该地点"));
    }

    private long countByLocation(Long siteId) {
        if (siteId == null) {
            return 0L;
        }
        Long count = officeSiteMapper.selectCount(new LambdaQueryWrapper<OfficeSite>()
                .eq(OfficeSite::getLocationId, siteId));
        return count == null ? 0L : count;
    }
}
