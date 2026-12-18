package com.bory.gad.site.service.impl;

import java.lang.reflect.Field;
import java.math.BigDecimal;

import com.bory.common.exception.ServiceException;
import com.bory.gad.site.domain.Site;
import com.bory.gad.site.domain.SiteChangeLog;
import com.bory.gad.site.domain.SiteUsage;
import com.bory.gad.site.domain.dto.SiteFormDTO;
import com.bory.gad.site.domain.dto.SiteMoveDTO;
import com.bory.gad.site.domain.dto.SiteUsageDTO;
import com.bory.gad.site.mapper.SiteChangeLogMapper;
import com.bory.gad.site.mapper.SiteMapper;
import com.bory.gad.site.mapper.SiteUsageMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.transaction.PlatformTransactionManager;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 地点 V2 验收用例（服务层）：五大领域根与并列顶级节点创建、用途必填与领域兼容、子级类型约束、
 * 编码不复用、跨域移动拒绝、环校验、删除父节点阻断、系统根仅可编辑基础信息。
 */
class SiteServiceImplV2AcceptanceTest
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

    private Site site(Long id, Long parentId, String code, String domain, String usage,
                      String type, String status, String path, int level, int selectable)
    {
        Site site = new Site();
        site.setId(id);
        site.setParentId(parentId);
        site.setSiteCode(code);
        site.setSiteName(code);
        site.setDomainCode(domain);
        site.setPrimaryUsage(usage);
        site.setLocationType(type);
        site.setStatus(status);
        site.setNodePath(path);
        site.setNodeLevel(level);
        site.setIsSelectable(selectable);
        site.setSortOrder(10);
        return site;
    }

    private SiteFormDTO form(Long parentId, String usage, String type)
    {
        SiteFormDTO dto = new SiteFormDTO();
        dto.setParentId(parentId);
        dto.setSiteName("验收地点");
        dto.setPrimaryUsage(usage);
        dto.setLocationType(type);
        dto.setStatus("ENABLED");
        return dto;
    }

    @Test
    void loc001CreatesTopLevelNodeWithExplicitDomain()
    {
        when(siteMapper.countAnyByCode("A")).thenReturn(0L);
        when(siteMapper.insert(any(Site.class))).thenAnswer(invocation -> {
            Site inserted = invocation.getArgument(0);
            inserted.setId(501L);
            return 1;
        });

        SiteFormDTO dto = form(0L, "OFFICE", "BUILDING");
        dto.setSiteName("华东办公中心");
        dto.setDomainCode("OFFICE");
        Long id = service.insertSite(dto);

        assertEquals(501L, id);
        ArgumentCaptor<Site> captor = ArgumentCaptor.forClass(Site.class);
        verify(siteMapper).insert(captor.capture());
        Site inserted = captor.getValue();
        assertEquals("A", inserted.getSiteCode());
        assertEquals(0L, inserted.getParentId());
        assertEquals("/0/501/", inserted.getNodePath());
        assertEquals(1, inserted.getNodeLevel());
        assertEquals("OFFICE", inserted.getDomainCode());
        assertEquals("OFFICE", inserted.getPrimaryUsage());
        assertEquals("BUILDING", inserted.getLocationType());
        assertEquals(1, inserted.getIsSelectable());
        verify(siteMapper).updateById(inserted);
        verify(siteUsageMapper).insert(any(SiteUsage.class));
        verify(changeLogMapper).insert(any(SiteChangeLog.class));
    }

    @Test
    void topLevelAcceptsNullParentIdAsRoot()
    {
        when(siteMapper.insert(any(Site.class))).thenAnswer(invocation -> {
            Site inserted = invocation.getArgument(0);
            inserted.setId(502L);
            return 1;
        });

        SiteFormDTO dto = form(null, "WAREHOUSE", "WAREHOUSE");
        dto.setSiteCode("T-WH-TOP");
        dto.setDomainCode("WAREHOUSE");
        Long id = service.insertSite(dto);

        assertEquals(502L, id);
        ArgumentCaptor<Site> captor = ArgumentCaptor.forClass(Site.class);
        verify(siteMapper).insert(captor.capture());
        Site inserted = captor.getValue();
        assertEquals("T-WH-TOP", inserted.getSiteCode());
        assertEquals(0L, inserted.getParentId());
        assertEquals("/0/502/", inserted.getNodePath());
        assertEquals(1, inserted.getNodeLevel());
        assertEquals("WAREHOUSE", inserted.getDomainCode());
    }

    @Test
    void rejectsTopLevelWithoutDomain()
    {
        SiteFormDTO dto = form(0L, "OFFICE", "BUILDING");
        ServiceException ex = assertThrows(ServiceException.class, () -> service.insertSite(dto));
        assertTrue(ex.getMessage().contains("必须选择所属领域"));
        verify(siteMapper, never()).insert(any(Site.class));
    }

    @Test
    void rejectsTopLevelUsageOutsideDomain()
    {
        SiteFormDTO dto = form(0L, "PRODUCTION", "BUILDING");
        dto.setDomainCode("OFFICE");
        ServiceException ex = assertThrows(ServiceException.class, () -> service.insertSite(dto));
        assertTrue(ex.getMessage().contains("领域「办公地点」不允许用途"));
        verify(siteMapper, never()).insert(any(Site.class));
    }

    @Test
    void rejectsTopLevelWithoutPhysicalType()
    {
        SiteFormDTO dto = form(0L, "OFFICE", null);
        dto.setDomainCode("OFFICE");
        ServiceException ex = assertThrows(ServiceException.class, () -> service.insertSite(dto));
        assertTrue(ex.getMessage().contains("必须选择物理类型"));
        verify(siteMapper, never()).insert(any(Site.class));
    }

    @Test
    void rejectsTopLevelWithSystemUsage()
    {
        SiteFormDTO dto = form(0L, "SYSTEM", "OTHER");
        dto.setDomainCode("OFFICE");
        ServiceException ex = assertThrows(ServiceException.class, () -> service.insertSite(dto));
        assertTrue(ex.getMessage().contains("地点用途不合法"));
        verify(siteMapper, never()).insert(any(Site.class));
    }

    @Test
    void topLevelAutoCodeSkipsOccupiedLetters()
    {
        when(siteMapper.countAnyByCode("A")).thenReturn(1L);
        when(siteMapper.countAnyByCode("B")).thenReturn(0L);
        when(siteMapper.insert(any(Site.class))).thenAnswer(invocation -> {
            Site inserted = invocation.getArgument(0);
            inserted.setId(503L);
            return 1;
        });

        SiteFormDTO dto = form(0L, "WAREHOUSE", "WAREHOUSE");
        dto.setDomainCode("WAREHOUSE");
        service.insertSite(dto);

        ArgumentCaptor<Site> captor = ArgumentCaptor.forClass(Site.class);
        verify(siteMapper).insert(captor.capture());
        assertEquals("B", captor.getValue().getSiteCode());
    }

    @Test
    void topLevelAutoCodeExhaustedRequiresManualCode()
    {
        when(siteMapper.countAnyByCode(anyString())).thenReturn(1L);
        SiteFormDTO dto = form(0L, "OFFICE", "BUILDING");
        dto.setDomainCode("OFFICE");
        ServiceException ex = assertThrows(ServiceException.class, () -> service.insertSite(dto));
        assertTrue(ex.getMessage().contains("A-Z 已全部使用"));
        verify(siteMapper, never()).insert(any(Site.class));
    }

    @Test
    void loc002InsertInheritsParentDomain()
    {
        Site parent = site(1L, 0L, "TOP-OFFICE", "OFFICE", "SYSTEM", "OTHER",
                "ENABLED", "/0/1/", 1, 0);
        when(siteMapper.selectById(1L)).thenReturn(parent);
        when(siteMapper.countAnyByCode("T-OFFICE-01")).thenReturn(0L);
        when(siteMapper.insert(any(Site.class))).thenAnswer(invocation -> {
            Site inserted = invocation.getArgument(0);
            inserted.setId(501L);
            return 1;
        });

        SiteFormDTO dto = form(1L, "OFFICE", "ROOM");
        dto.setSiteCode("T-OFFICE-01");
        dto.setQrContent("QR32-012345678901234567890123456");
        assertEquals(32, dto.getQrContent().length());

        Long id = service.insertSite(dto);

        assertEquals(501L, id);
        ArgumentCaptor<Site> captor = ArgumentCaptor.forClass(Site.class);
        verify(siteMapper).insert(captor.capture());
        Site inserted = captor.getValue();
        assertEquals("OFFICE", inserted.getDomainCode());
        assertEquals(1L, inserted.getParentId());
        assertEquals("/0/1/501/", inserted.getNodePath());
        assertEquals(2, inserted.getNodeLevel());
        assertEquals(1, inserted.getIsSelectable());
        assertEquals("QR32-012345678901234567890123456", inserted.getQrContent());
        verify(siteMapper).updateById(inserted);
        verify(siteUsageMapper).insert(any(SiteUsage.class));
        verify(changeLogMapper).insert(any(SiteChangeLog.class));
    }

    @Test
    void loc004RejectsMissingPrimaryUsage()
    {
        SiteFormDTO dto = form(1L, null, "ROOM");
        ServiceException nullUsage = assertThrows(ServiceException.class, () -> service.insertSite(dto));
        assertTrue(nullUsage.getMessage().contains("地点用途不合法"));

        dto.setPrimaryUsage("");
        ServiceException blankUsage = assertThrows(ServiceException.class, () -> service.insertSite(dto));
        assertTrue(blankUsage.getMessage().contains("地点用途不合法"));
        verify(siteMapper, never()).selectById(any());
    }

    @Test
    void rejectsUsageOutsideParentDomain()
    {
        Site officeRoot = site(1L, 0L, "TOP-OFFICE", "OFFICE", "SYSTEM", "OTHER",
                "ENABLED", "/0/1/", 1, 0);
        when(siteMapper.selectById(1L)).thenReturn(officeRoot);

        SiteFormDTO dto = form(1L, "PRODUCTION", "ROOM");
        ServiceException ex = assertThrows(ServiceException.class, () -> service.insertSite(dto));
        assertTrue(ex.getMessage().contains("领域「办公地点」不允许用途"));
        verify(siteMapper, never()).insert(any(Site.class));
    }

    @Test
    void rejectsIncompatibleChildLocationType()
    {
        Site bin = site(10L, 2L, "C101", "WAREHOUSE", "BIN", "BIN",
                "ENABLED", "/0/2/10/", 3, 1);
        when(siteMapper.selectById(10L)).thenReturn(bin);

        SiteFormDTO dto = form(10L, "ZONE", "ZONE");
        ServiceException ex = assertThrows(ServiceException.class, () -> service.insertSite(dto));
        assertTrue(ex.getMessage().contains("不允许挂接子类型"));
        verify(siteMapper, never()).insert(any(Site.class));
    }

    @Test
    void rejectsReusingDeletedSiteCode()
    {
        Site officeRoot = site(1L, 0L, "TOP-OFFICE", "OFFICE", "SYSTEM", "OTHER",
                "ENABLED", "/0/1/", 1, 0);
        when(siteMapper.selectById(1L)).thenReturn(officeRoot);
        when(siteMapper.countAnyByCode("OLD-01")).thenReturn(1L);

        SiteFormDTO dto = form(1L, "OFFICE", "ROOM");
        dto.setSiteCode("OLD-01");
        ServiceException ex = assertThrows(ServiceException.class, () -> service.insertSite(dto));
        assertTrue(ex.getMessage().contains("编码不可复用"));
        verify(siteMapper, never()).insert(any(Site.class));
    }

    @Test
    void rejectsQrContentOver32Characters()
    {
        Site officeRoot = site(1L, 0L, "TOP-OFFICE", "OFFICE", "SYSTEM", "OTHER",
                "ENABLED", "/0/1/", 1, 0);
        when(siteMapper.selectById(1L)).thenReturn(officeRoot);

        SiteFormDTO dto = form(1L, "OFFICE", "ROOM");
        dto.setQrContent("123456789012345678901234567890123");
        ServiceException ex = assertThrows(ServiceException.class, () -> service.insertSite(dto));
        assertTrue(ex.getMessage().contains("不能超过32个字符"));
        verify(siteMapper, never()).insert(any(Site.class));
    }

    @Test
    void loc003And006RejectCrossDomainMove()
    {
        Site warehouseNode = site(20L, 2L, "W1", "WAREHOUSE", "WAREHOUSE", "WAREHOUSE",
                "ENABLED", "/0/2/20/", 2, 1);
        Site productionRoot = site(3L, 0L, "TOP-PRODUCTION", "PRODUCTION", "SYSTEM", "OTHER",
                "ENABLED", "/0/3/", 1, 0);
        when(siteMapper.selectById(20L)).thenReturn(warehouseNode);
        when(siteMapper.selectById(3L)).thenReturn(productionRoot);

        SiteMoveDTO move = new SiteMoveDTO();
        move.setSiteId(20L);
        move.setTargetParentId(3L);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.moveSiteNode(move));
        assertTrue(ex.getMessage().contains("禁止跨顶级领域移动"));
        verify(siteMapper, never()).updateById(any(Site.class));
        verify(siteMapper, never()).updateDescendantPaths(any(), any(), anyInt());
    }

    @Test
    void loc007RejectsMoveIntoSelfOrDescendant()
    {
        Site node = site(20L, 1L, "AREA-1", "OFFICE", "OFFICE", "AREA",
                "ENABLED", "/0/1/20/", 2, 1);
        Site descendant = site(21L, 20L, "ROOM-1", "OFFICE", "OFFICE", "ROOM",
                "ENABLED", "/0/1/20/21/", 3, 1);
        when(siteMapper.selectById(20L)).thenReturn(node);
        when(siteMapper.selectById(21L)).thenReturn(descendant);

        SiteMoveDTO intoDescendant = new SiteMoveDTO();
        intoDescendant.setSiteId(20L);
        intoDescendant.setTargetParentId(21L);
        ServiceException descendantEx = assertThrows(ServiceException.class,
                () -> service.moveSiteNode(intoDescendant));
        assertTrue(descendantEx.getMessage().contains("子孙节点"));

        SiteMoveDTO intoSelf = new SiteMoveDTO();
        intoSelf.setSiteId(20L);
        intoSelf.setTargetParentId(20L);
        ServiceException selfEx = assertThrows(ServiceException.class, () -> service.moveSiteNode(intoSelf));
        assertTrue(selfEx.getMessage().contains("移动到自身节点"));
        verify(siteMapper, never()).updateById(any(Site.class));
    }

    @Test
    void loc008RejectsDeletingNodeWithChildren()
    {
        Site node = site(20L, 1L, "AREA-1", "OFFICE", "OFFICE", "AREA",
                "ENABLED", "/0/1/20/", 2, 1);
        when(siteMapper.selectById(20L)).thenReturn(node);
        when(siteMapper.selectCount(any())).thenReturn(2L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.deleteSite(20L, "测试"));
        assertTrue(ex.getMessage().contains("存在下级地点"));
        verify(siteMapper, never()).softDeleteById(any(), any());
        verify(changeLogMapper, never()).insert(any(SiteChangeLog.class));
    }

    @Test
    void systemRootAllowsBasicInfoUpdate()
    {
        Site root = site(1L, 0L, "TOP-WAREHOUSE", "WAREHOUSE", "SYSTEM", "OTHER",
                "ENABLED", "/0/1/", 1, 0);
        when(siteMapper.selectById(1L)).thenReturn(root);

        SiteFormDTO dto = form(0L, "SYSTEM", "OTHER");
        dto.setSiteCode("TOP-WAREHOUSE");
        dto.setSiteName("华东仓库中心");
        dto.setSortOrder(25);
        dto.setManagerName("仓库负责人");
        dto.setAddress("昆山厂区东侧");
        dto.setRemark("管理员可维护的基础信息");
        dto.setLongitude(new BigDecimal("120.9800000"));
        dto.setLatitude(new BigDecimal("31.3800000"));

        service.updateSite(1L, dto);

        assertEquals("TOP-WAREHOUSE", root.getSiteCode());
        assertEquals("华东仓库中心", root.getSiteName());
        assertEquals("WAREHOUSE", root.getDomainCode());
        assertEquals("SYSTEM", root.getPrimaryUsage());
        assertEquals("OTHER", root.getLocationType());
        assertEquals("ENABLED", root.getStatus());
        assertEquals(0L, root.getParentId());
        assertEquals(25, root.getSortOrder());
        assertEquals("仓库负责人", root.getManagerName());
        assertEquals("昆山厂区东侧", root.getAddress());
        assertEquals("管理员可维护的基础信息", root.getRemark());
        assertEquals(new BigDecimal("120.9800000"), root.getLongitude());
        assertEquals(new BigDecimal("31.3800000"), root.getLatitude());
        verify(siteMapper).updateById(root);
        verify(changeLogMapper).insert(any(SiteChangeLog.class));
        verify(siteUsageMapper, never()).insert(any(SiteUsage.class));
    }

    @Test
    void systemRootRejectsProtectedFieldChanges()
    {
        Site root = site(1L, 0L, "TOP-WAREHOUSE", "WAREHOUSE", "SYSTEM", "OTHER",
                "ENABLED", "/0/1/", 1, 0);
        when(siteMapper.selectById(1L)).thenReturn(root);

        SiteFormDTO usageDto = form(0L, "WAREHOUSE", "OTHER");
        usageDto.setSiteCode("TOP-WAREHOUSE");
        ServiceException usageEx = assertThrows(ServiceException.class,
                () -> service.updateSite(1L, usageDto));
        assertTrue(usageEx.getMessage().contains("主要用途固定为 SYSTEM"));

        SiteFormDTO typeDto = form(0L, "SYSTEM", "BUILDING");
        typeDto.setSiteCode("TOP-WAREHOUSE");
        ServiceException typeEx = assertThrows(ServiceException.class,
                () -> service.updateSite(1L, typeDto));
        assertTrue(typeEx.getMessage().contains("不允许修改物理类型"));

        SiteFormDTO statusDto = form(0L, "SYSTEM", "OTHER");
        statusDto.setSiteCode("TOP-WAREHOUSE");
        statusDto.setStatus("DISABLED");
        ServiceException statusEx = assertThrows(ServiceException.class,
                () -> service.updateSite(1L, statusDto));
        assertTrue(statusEx.getMessage().contains("不允许启停"));

        SiteFormDTO parentDto = form(2L, "SYSTEM", "OTHER");
        parentDto.setSiteCode("TOP-WAREHOUSE");
        ServiceException parentEx = assertThrows(ServiceException.class,
                () -> service.updateSite(1L, parentDto));
        assertTrue(parentEx.getMessage().contains("不允许修改上级层级"));

        SiteFormDTO codeDto = form(0L, "SYSTEM", "OTHER");
        codeDto.setSiteCode("TOP-OTHER");
        ServiceException codeEx = assertThrows(ServiceException.class,
                () -> service.updateSite(1L, codeDto));
        assertTrue(codeEx.getMessage().contains("不允许修改地点编码"));

        SiteFormDTO qrDto = form(0L, "SYSTEM", "OTHER");
        qrDto.setSiteCode("TOP-WAREHOUSE");
        qrDto.setQrContent("QR-ROOT");
        ServiceException qrEx = assertThrows(ServiceException.class,
                () -> service.updateSite(1L, qrDto));
        assertTrue(qrEx.getMessage().contains("不允许填写二维码内容"));

        verify(siteMapper, never()).updateById(any(Site.class));
        verify(changeLogMapper, never()).insert(any(SiteChangeLog.class));
    }

    @Test
    void systemRootStillBlocksMoveStatusDeleteAndUsage()
    {
        Site root = site(1L, 0L, "TOP-WAREHOUSE", "WAREHOUSE", "SYSTEM", "OTHER",
                "ENABLED", "/0/1/", 1, 0);
        when(siteMapper.selectById(1L)).thenReturn(root);

        SiteMoveDTO move = new SiteMoveDTO();
        move.setSiteId(1L);
        move.setTargetParentId(2L);
        ServiceException moveEx = assertThrows(ServiceException.class, () -> service.moveSiteNode(move));
        assertTrue(moveEx.getMessage().contains("系统顶级领域根不允许移动"));

        ServiceException statusEx = assertThrows(ServiceException.class,
                () -> service.changeSiteStatus(1L, "DISABLED", "测试"));
        assertTrue(statusEx.getMessage().contains("系统顶级领域根不允许启停"));

        ServiceException deleteEx = assertThrows(ServiceException.class, () -> service.deleteSite(1L, "测试"));
        assertTrue(deleteEx.getMessage().contains("系统顶级领域根不允许删除"));

        SiteUsageDTO usage = new SiteUsageDTO();
        usage.setUsageCode("WAREHOUSE");
        usage.setIsPrimary(1);
        ServiceException usageEx = assertThrows(ServiceException.class,
                () -> service.saveSiteUsages(1L, List.of(usage)));
        assertTrue(usageEx.getMessage().contains("系统顶级领域根不允许配置用途"));
        verify(siteMapper, never()).updateById(any(Site.class));
    }

    @Test
    void updateRejectsUsageOutsideDomain()
    {
        Site node = site(20L, 2L, "C1", "WAREHOUSE", "WAREHOUSE", "WAREHOUSE",
                "ENABLED", "/0/2/20/", 2, 1);
        when(siteMapper.selectById(20L)).thenReturn(node);

        SiteFormDTO dto = form(2L, "PRODUCTION", "WAREHOUSE");
        ServiceException ex = assertThrows(ServiceException.class, () -> service.updateSite(20L, dto));
        assertTrue(ex.getMessage().contains("领域「仓库地点」不允许用途"));
        verify(siteMapper, never()).updateById(any(Site.class));
    }

    @Test
    void rejectsMoveIntoDisabledParent()
    {
        Site node = site(20L, 1L, "A1", "OFFICE", "OFFICE", "ROOM",
                "ENABLED", "/0/1/20/", 2, 1);
        Site disabledTarget = site(21L, 1L, "A2", "OFFICE", "OFFICE", "AREA",
                "DISABLED", "/0/1/21/", 2, 1);
        when(siteMapper.selectById(20L)).thenReturn(node);
        when(siteMapper.selectById(21L)).thenReturn(disabledTarget);

        SiteMoveDTO move = new SiteMoveDTO();
        move.setSiteId(20L);
        move.setTargetParentId(21L);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.moveSiteNode(move));
        assertTrue(ex.getMessage().contains("目标上级地点处于停用状态"));
        verify(siteMapper, never()).updateById(any(Site.class));
    }
}
