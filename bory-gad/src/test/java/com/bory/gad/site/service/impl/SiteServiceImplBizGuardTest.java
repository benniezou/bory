package com.bory.gad.site.service.impl;

import java.lang.reflect.Field;
import java.util.List;

import com.bory.common.exception.ServiceException;
import com.bory.gad.site.domain.Site;
import com.bory.gad.site.domain.SiteChangeLog;
import com.bory.gad.site.domain.dto.SiteFormDTO;
import com.bory.gad.site.mapper.SiteChangeLogMapper;
import com.bory.gad.site.mapper.SiteMapper;
import com.bory.gad.site.mapper.SiteUsageMapper;
import com.bory.gad.site.service.SiteReferenceGuard;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 地点删除/停用的业务引用守卫：存在库存余额或生产单据引用时必须阻断；
 * 启用动作不查引用（引用只在收口方向阻断）。
 */
class SiteServiceImplBizGuardTest
{
    private SiteMapper siteMapper;

    private SiteUsageMapper siteUsageMapper;

    private SiteChangeLogMapper changeLogMapper;

    private SiteServiceImpl service;

    @BeforeEach
    void setUp()
    {
        siteMapper = mock(SiteMapper.class);
        siteUsageMapper = mock(SiteUsageMapper.class);
        changeLogMapper = mock(SiteChangeLogMapper.class);
        service = new SiteServiceImpl();
        inject("siteMapper", siteMapper);
        inject("siteUsageMapper", siteUsageMapper);
        inject("siteChangeLogMapper", changeLogMapper);
        inject("objectMapper", mock(ObjectMapper.class));
        inject("transactionManager", mock(PlatformTransactionManager.class));
    }

    private void inject(String field, Object value)
    {
        try
        {
            Field f = SiteServiceImpl.class.getDeclaredField(field);
            f.setAccessible(true);
            f.set(service, value);
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException(e);
        }
    }

    private Site site(String status)
    {
        Site site = new Site();
        site.setId(5L);
        site.setSiteCode("SITE-5");
        site.setSiteName("测试地点");
        site.setStatus(status);
        site.setParentId(0L);
        return site;
    }

    @Test
    void deleteBlockedByInventoryGuard()
    {
        when(siteMapper.selectById(5L)).thenReturn(site("ENABLED"));
        when(siteMapper.selectCount(any())).thenReturn(0L);
        inject("siteReferenceGuards", List.<SiteReferenceGuard>of(
                siteId -> "库存余额引用（仓库/库区/库位）"));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.deleteSite(5L, "测试"));
        assertTrue(ex.getMessage().contains("禁止删除"));
        verify(siteMapper, never()).softDeleteById(any(), any());
    }

    @Test
    void disableBlockedByGuard()
    {
        when(siteMapper.selectById(5L)).thenReturn(site("ENABLED"));
        inject("siteReferenceGuards", List.<SiteReferenceGuard>of(
                siteId -> "生产工单站点引用（车间/目标仓库/库区/库位）"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeSiteStatus(5L, "DISABLED", "测试"));
        assertTrue(ex.getMessage().contains("禁止停用"));
        verify(changeLogMapper, never()).insert(any(SiteChangeLog.class));
    }

    @Test
    void updateSiteDisableBlockedByGuard()
    {
        when(siteMapper.selectById(5L)).thenReturn(site("ENABLED"));
        inject("siteReferenceGuards", List.<SiteReferenceGuard>of(
                siteId -> "库存余额引用（仓库/库区/库位）"));
        SiteFormDTO dto = new SiteFormDTO();
        dto.setSiteName("测试地点");
        dto.setPrimaryUsage("GENERAL");
        dto.setStatus("DISABLED");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.updateSite(5L, dto));
        assertTrue(ex.getMessage().contains("禁止停用"));
        verify(siteMapper, never()).updateById(any(Site.class));
    }

    @Test
    void enableDoesNotConsultGuards()
    {
        when(siteMapper.selectById(5L)).thenReturn(site("DISABLED"));
        SiteReferenceGuard guard = mock(SiteReferenceGuard.class);
        inject("siteReferenceGuards", List.of(guard));

        assertDoesNotThrow(() -> service.changeSiteStatus(5L, "ENABLED", "测试"));
        verify(guard, never()).blockingReason(any());
    }

    @Test
    void deleteAllowedWhenNoGuards()
    {
        when(siteMapper.selectById(5L)).thenReturn(site("ENABLED"));
        when(siteMapper.selectCount(any())).thenReturn(0L);
        inject("siteReferenceGuards", List.of());

        assertDoesNotThrow(() -> service.deleteSite(5L, "测试"));
        verify(siteMapper).softDeleteById(5L, "SYSTEM");
        verify(changeLogMapper).insert(any(SiteChangeLog.class));
    }
}
