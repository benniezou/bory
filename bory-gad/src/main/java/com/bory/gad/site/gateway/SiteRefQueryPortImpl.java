package com.bory.gad.site.gateway;

import java.util.List;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.common.port.SiteRefQueryPort;
import com.bory.gad.site.domain.Site;
import com.bory.gad.site.mapper.SiteMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * {@link SiteRefQueryPort} 的 GAD 侧适配（EAM-00-B B5：资产模块析出归 FMS 后的只读入口）。
 * 只读、不回写；字段裁剪见端口定义。
 *
 * @author bory
 * @date 2026-12-26
 */
@Component
public class SiteRefQueryPortImpl implements SiteRefQueryPort
{
    private static final String STATUS_ENABLED = "ENABLED";

    @Autowired
    private SiteMapper siteMapper;

    @Override
    public SiteRef findById(Long siteId)
    {
        if (siteId == null)
        {
            return null;
        }
        return toRef(siteMapper.selectById(siteId));
    }

    @Override
    public List<SiteRef> findEnabled()
    {
        return siteMapper.selectList(new LambdaQueryWrapper<Site>()
                        .eq(Site::getStatus, STATUS_ENABLED))
                .stream().map(SiteRefQueryPortImpl::toRef).toList();
    }

    private static SiteRef toRef(Site site)
    {
        if (site == null)
        {
            return null;
        }
        return new SiteRef(site.getId(), site.getSiteCode(), site.getSiteName(),
                site.getStatus(), site.getPrimaryUsage(), site.getNodePath());
    }
}
