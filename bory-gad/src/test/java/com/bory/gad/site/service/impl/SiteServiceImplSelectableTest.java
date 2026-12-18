package com.bory.gad.site.service.impl;

import java.lang.reflect.Field;
import java.util.List;

import com.bory.gad.site.domain.Site;
import com.bory.gad.site.domain.vo.SiteTreeVO;
import com.bory.gad.site.mapper.SiteChangeLogMapper;
import com.bory.gad.site.mapper.SiteMapper;
import com.bory.gad.site.mapper.SiteUsageMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 统一地点选择器：顶级领域根不可选，但按 parentId 下钻顶级根时必须返回其可选下级；
 * 非可选中间节点同样在裁剪后保留其后代。
 */
class SiteServiceImplSelectableTest
{
    private SiteMapper siteMapper;

    private SiteServiceImpl service;

    @BeforeEach
    void setUp()
    {
        siteMapper = mock(SiteMapper.class);
        service = new SiteServiceImpl();
        inject("siteMapper", siteMapper);
        inject("siteUsageMapper", mock(SiteUsageMapper.class));
        inject("siteChangeLogMapper", mock(SiteChangeLogMapper.class));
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

    private Site site(Long id, Long parentId, String code, String domain, String usage,
                      Integer selectable, String nodePath, int level)
    {
        Site site = new Site();
        site.setId(id);
        site.setParentId(parentId);
        site.setSiteCode(code);
        site.setSiteName(code);
        site.setDomainCode(domain);
        site.setPrimaryUsage(usage);
        site.setLocationType("OTHER");
        site.setIsSelectable(selectable);
        site.setNodePath(nodePath);
        site.setNodeLevel(level);
        site.setStatus("ENABLED");
        site.setSortOrder(10);
        return site;
    }

    private List<Long> topIds(List<SiteTreeVO> nodes)
    {
        return nodes.stream().map(SiteTreeVO::getId).toList();
    }

    @Test
    void parentIdRootReturnsPromotedSelectableChildren()
    {
        when(siteMapper.selectList(any())).thenReturn(List.of(
                site(1L, 0L, "TOP-WAREHOUSE", "WAREHOUSE", "SYSTEM", 0, "/0/1/", 1),
                site(2L, 1L, "C1", "WAREHOUSE", "WAREHOUSE", 1, "/0/1/2/", 2),
                site(3L, 1L, "C2", "WAREHOUSE", "WAREHOUSE", 1, "/0/1/3/", 3)));

        List<SiteTreeVO> rows = service.selectSelectableSites(null, true, null, 1L,
                "WAREHOUSE", null, null);

        assertEquals(List.of(2L, 3L), topIds(rows));
    }

    @Test
    void parentIdNonSelectableIntermediateReturnsSelectableDescendants()
    {
        when(siteMapper.selectList(any())).thenReturn(List.of(
                site(1L, 0L, "TOP-OFFICE", "OFFICE", "SYSTEM", 0, "/0/1/", 1),
                site(2L, 1L, "A", "OFFICE", "OFFICE", 0, "/0/1/2/", 2),
                site(3L, 2L, "A01", "OFFICE", "IT_EQUIPMENT", 1, "/0/1/2/3/", 3)));

        List<SiteTreeVO> rows = service.selectSelectableSites(null, true, null, 2L,
                "OFFICE", null, null);

        assertEquals(List.of(3L), topIds(rows));
    }

    @Test
    void defaultExcludeRootsHidesSystemRoot()
    {
        when(siteMapper.selectList(any())).thenReturn(List.of(
                site(1L, 0L, "TOP-WAREHOUSE", "WAREHOUSE", "SYSTEM", 0, "/0/1/", 1),
                site(2L, 1L, "C1", "WAREHOUSE", "WAREHOUSE", 1, "/0/1/2/", 2)));

        List<SiteTreeVO> rows = service.selectSelectableSites(null, true, null, null,
                null, null, Boolean.TRUE);

        assertEquals(List.of(2L), topIds(rows));
    }

    @Test
    void includeRootsKeepsSystemRoot()
    {
        when(siteMapper.selectList(any())).thenReturn(List.of(
                site(1L, 0L, "TOP-WAREHOUSE", "WAREHOUSE", "SYSTEM", 0, "/0/1/", 1),
                site(2L, 1L, "C1", "WAREHOUSE", "WAREHOUSE", 1, "/0/1/2/", 2)));

        List<SiteTreeVO> rows = service.selectSelectableSites(null, true, null, null,
                null, null, Boolean.FALSE);

        assertEquals(1, rows.size());
        assertEquals(1L, rows.get(0).getId());
        assertTrue(rows.get(0).getChildren().stream().anyMatch(node -> node.getId().equals(2L)));
    }
}
