package com.bory.asset.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.bory.asset.service.impl.AssetSiteSupport;
import com.bory.asset.support.AssetTestSupport;
import com.bory.common.exception.ServiceException;
import com.bory.site.domain.Site;
import com.bory.site.mapper.SiteMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class AssetSiteSupportTest
{
    @Test
    @DisplayName("设备类只允许落在生产/设备/通用用途节点")
    void equipmentWhitelist()
    {
        AssetSiteSupport support = support(site(1L, "PRODUCTION"), site(2L, "OFFICE"));
        assertSame("A车间", support.requireSiteForCategory(1L, "EQUIPMENT").getSiteName());
        ServiceException ex = assertThrows(ServiceException.class,
                () -> support.requireSiteForCategory(2L, "EQUIPMENT"));
        assertTrue(ex.getMessage().contains("设备类资产"));
    }

    @Test
    @DisplayName("电脑/服务器只允许办公或通用；监控允许安防/办公/通用")
    void computerAndCameraWhitelist()
    {
        AssetSiteSupport support = support(site(2L, "OFFICE"), site(3L, "SAFETY"), site(1L, "PRODUCTION"));
        assertSame("办公区", support.requireSiteForCategory(2L, "COMPUTER").getSiteName());
        assertSame("办公区", support.requireSiteForCategory(2L, "SERVER").getSiteName());
        assertSame("安防区", support.requireSiteForCategory(3L, "CAMERA").getSiteName());
        assertThrows(ServiceException.class, () -> support.requireSiteForCategory(1L, "COMPUTER"));
    }

    @Test
    @DisplayName("通用资产不校验用途；GENERAL 用途与空用途节点都放行受限大类")
    void generalBypasses()
    {
        AssetSiteSupport support = support(site(1L, "GENERAL"), site(8L, null));
        assertEquals("A车间", support.requireSiteForCategory(1L, "GENERAL").getSiteName());
        // GENERAL 用途节点对受限大类放行
        assertEquals("A车间", support.requireSiteForCategory(1L, "COMPUTER").getSiteName());
        // 用途为空归一为 GENERAL，同样放行
        assertEquals("节点8", support.requireSiteForCategory(8L, "EQUIPMENT").getSiteName());
        // 空大类（未分类）不限制，不能因 Map.of 的 null key 语义抛 NPE
        assertEquals("节点8", support.requireSiteForCategory(8L, null).getSiteName());
    }

    @Test
    @DisplayName("requireUsage 只认指定用途，报废处置区仅接受仓库")
    void requireUsage()
    {
        AssetSiteSupport support = support(site(5L, "WAREHOUSE"), site(1L, "PRODUCTION"));
        assertSame("成品仓", support.requireUsage(5L, AssetSiteSupport.USAGE_WAREHOUSE).getSiteName());
        ServiceException ex = assertThrows(ServiceException.class,
                () -> support.requireUsage(1L, AssetSiteSupport.USAGE_WAREHOUSE));
        assertTrue(ex.getMessage().contains("仓库"));
    }

    @Test
    @DisplayName("isWithin 按物化路径判定子树（斜杠分隔，前缀自带边界）")
    void isWithinPath()
    {
        Site zone = site(10L, "ZONE");
        zone.setNodePath("/0/1/10/");
        Site bin = site(11L, "BIN");
        bin.setNodePath("/0/1/10/11/");
        Site other = site(12L, "BIN");
        other.setNodePath("/0/1/12/");
        // 关键边界：/0/1/100/ 不能被 /0/1/10/ 误吞
        Site lookalike = site(100L, "ZONE");
        lookalike.setNodePath("/0/1/100/");

        assertTrue(AssetSiteSupport.isWithin(bin, zone));
        assertTrue(AssetSiteSupport.isWithin(zone, zone));
        assertEquals(false, AssetSiteSupport.isWithin(other, zone));
        assertEquals(false, AssetSiteSupport.isWithin(lookalike, zone));
        assertEquals(false, AssetSiteSupport.isWithin(zone, bin));
    }

    private static AssetSiteSupport support(Site... sites)
    {
        AssetSiteSupport support = new AssetSiteSupport();
        AssetTestSupport.inject(support, AssetSiteSupport.class, "siteMapper",
                AssetTestSupport.proxy(SiteMapper.class, (m, a) -> {
                    if (!"selectById".equals(m))
                    {
                        throw new UnsupportedOperationException(m);
                    }
                    Long id = (Long) a[0];
                    for (Site site : sites)
                    {
                        if (site.getId().equals(id))
                        {
                            return site;
                        }
                    }
                    return null;
                }));
        return support;
    }

    private static Site site(Long id, String usage)
    {
        Site site = new Site();
        site.setId(id);
        site.setSiteName(switch (id.intValue())
        {
            case 1 -> "A车间";
            case 2 -> "办公区";
            case 3 -> "安防区";
            case 5 -> "成品仓";
            default -> "节点" + id;
        });
        site.setPrimaryUsage(usage);
        site.setStatus("ENABLED");
        return site;
    }
}
