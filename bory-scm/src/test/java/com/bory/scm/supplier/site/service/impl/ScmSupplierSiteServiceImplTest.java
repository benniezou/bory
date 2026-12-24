package com.bory.scm.supplier.site.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.master.domain.ScmSupplier;
import com.bory.scm.supplier.master.mapper.ScmSupplierMapper;
import com.bory.scm.supplier.master.support.ScmNumberService;
import com.bory.scm.supplier.site.domain.ScmSupplierSite;
import com.bory.scm.supplier.site.domain.ScmSupplierSiteUsage;
import com.bory.scm.supplier.site.domain.ScmSupplierSiteVersion;
import com.bory.scm.supplier.site.dto.ScmSupplierSiteDtos;
import com.bory.scm.supplier.site.dto.ScmSupplierSiteDtos.UsageSelection;
import com.bory.scm.supplier.site.mapper.ScmSupplierSiteMapper;
import com.bory.scm.supplier.site.mapper.ScmSupplierSiteUsageMapper;
import com.bory.scm.supplier.site.mapper.ScmSupplierSiteVersionMapper;
import com.bory.scm.supplier.site.vo.ScmSupplierSiteVOs.SiteUsageVO;
import com.bory.scm.supplier.site.vo.ScmSupplierSiteVOs.SiteVO;
import com.bory.scm.supplier.site.vo.ScmSupplierSiteVOs.SiteVersionVO;

class ScmSupplierSiteServiceImplTest
{
    private ScmSupplierMapper supplierMapper;
    private ScmSupplierSiteMapper siteMapper;
    private ScmSupplierSiteUsageMapper usageMapper;
    private ScmSupplierSiteVersionMapper versionMapper;
    private ScmNumberService numberService;
    private ScmSupplierSiteServiceImpl service;

    @BeforeEach
    void setUp()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, ScmSupplier.class);
        TableInfoHelper.initTableInfo(assistant, ScmSupplierSite.class);
        TableInfoHelper.initTableInfo(assistant, ScmSupplierSiteUsage.class);
        TableInfoHelper.initTableInfo(assistant, ScmSupplierSiteVersion.class);
        supplierMapper = mock(ScmSupplierMapper.class);
        siteMapper = mock(ScmSupplierSiteMapper.class);
        usageMapper = mock(ScmSupplierSiteUsageMapper.class);
        versionMapper = mock(ScmSupplierSiteVersionMapper.class);
        numberService = mock(ScmNumberService.class);
        when(numberService.next(eq("SCM_SUPPLIER_SITE"), anyLong())).thenReturn("SCM-ST-202612-000001");
        service = new ScmSupplierSiteServiceImpl(supplierMapper, siteMapper, usageMapper, versionMapper, numberService);
        when(supplierMapper.selectById(5L)).thenReturn(supplier(5L, "ACTIVE"));
        when(supplierMapper.selectByIdForUpdate(5L)).thenReturn(supplier(5L, "ACTIVE"));
    }

    @Test
    void createDraftSiteGeneratesNumberPersistsUsagesAndWritesInitialVersion()
    {
        List<ScmSupplierSite> insertedSites = new ArrayList<>();
        List<ScmSupplierSiteUsage> insertedUsages = new ArrayList<>();
        when(siteMapper.insert(any(ScmSupplierSite.class))).thenAnswer(inv -> {
            insertedSites.add(inv.getArgument(0));
            return 1;
        });
        when(usageMapper.insert(any(ScmSupplierSiteUsage.class))).thenAnswer(inv -> {
            insertedUsages.add(inv.getArgument(0));
            return 1;
        });

        SiteVO vo = service.create(fullRequest(5L, null,
                List.of(new UsageSelection("office", null), new UsageSelection("WAREHOUSE", 1)), 99L), 99L);

        assertEquals(1, insertedSites.size());
        ScmSupplierSite saved = insertedSites.get(0);
        assertNotNull(saved.getId());
        assertEquals(5L, saved.getSupplierId());
        assertEquals("SCM-ST-202612-000001", saved.getSiteCode());
        assertEquals("杭州一号仓", saved.getSiteName());
        assertEquals("CN", saved.getCountryCode());
        assertEquals("DRAFT", saved.getStatus());
        assertEquals(1, saved.getVersion());
        assertNotNull(saved.getCurrentVersionId());
        assertNotNull(saved.getCreatedAt());
        assertNotNull(saved.getUpdatedAt());
        verify(numberService).next("SCM_SUPPLIER_SITE", saved.getId());

        assertEquals(2, insertedUsages.size());
        ScmSupplierSiteUsage first = insertedUsages.get(0);
        ScmSupplierSiteUsage second = insertedUsages.get(1);
        assertEquals(saved.getId(), first.getSupplierSiteId());
        assertEquals("WAREHOUSE", first.getUsageCode());
        assertEquals(1, first.getIsPrimary());
        assertEquals(1, first.getIsCurrent());
        assertNotNull(first.getEffectiveAt());
        assertNull(first.getExpireAt());
        assertEquals("OFFICE", second.getUsageCode());
        assertEquals(0, second.getIsPrimary());

        assertEquals(2, vo.usages().size());
        assertEquals("WAREHOUSE", vo.usages().get(0).usageCode());
        assertEquals("OFFICE", vo.usages().get(1).usageCode());

        ArgumentCaptor<ScmSupplierSiteVersion> versionCaptor = ArgumentCaptor.forClass(ScmSupplierSiteVersion.class);
        verify(versionMapper).insert(versionCaptor.capture());
        ScmSupplierSiteVersion version = versionCaptor.getValue();
        assertEquals(saved.getCurrentVersionId(), version.getId());
        assertEquals(saved.getId(), version.getSupplierSiteId());
        assertEquals(1, version.getVersionNo());
        assertEquals(1, version.getSnapshotSchemaVersion());
        assertEquals("新增地点", version.getChangeReason());
        assertTrue(version.getSiteSnapshot().contains("\"siteName\":\"杭州一号仓\""));
        assertTrue(version.getSiteSnapshot().contains("\"usageCode\":\"WAREHOUSE\""));
        assertTrue(version.getSnapshotDigest().matches("[0-9a-f]{64}"));
    }

    @Test
    void createActiveSiteWithCompleteDataSucceeds()
    {
        when(siteMapper.insert(any(ScmSupplierSite.class))).thenReturn(1);
        when(usageMapper.insert(any(ScmSupplierSiteUsage.class))).thenReturn(1);

        SiteVO vo = service.create(fullRequest(5L, "active",
                List.of(new UsageSelection("OFFICE", 1)), 99L), 99L);

        assertEquals("ACTIVE", vo.status());
        assertEquals(1, vo.usages().size());
    }

    @Test
    void createRejectsTerminatedSupplier()
    {
        when(supplierMapper.selectByIdForUpdate(6L)).thenReturn(supplier(6L, "TERMINATED"));

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.create(fullRequest(6L, null, List.of(), 99L), 99L));

        assertEquals("供应商已终止合作，不能新增地点", e.getMessage());
        verify(siteMapper, never()).insert(any(ScmSupplierSite.class));
    }

    @Test
    void createRejectsMissingSupplierWithNotFound()
    {
        when(supplierMapper.selectByIdForUpdate(404L)).thenReturn(null);

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.create(fullRequest(404L, null, List.of(), 99L), 99L));

        assertEquals(HttpStatus.NOT_FOUND, e.getCode());
        verify(siteMapper, never()).insert(any(ScmSupplierSite.class));
    }

    @Test
    void createRejectsMissingOperator()
    {
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.create(fullRequest(5L, null, List.of(), 99L), null));

        assertEquals("操作人不能为空", e.getMessage());
        verify(siteMapper, never()).insert(any(ScmSupplierSite.class));
    }

    @Test
    void createRejectsInvalidStatus()
    {
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.create(fullRequest(5L, "BAD", List.of(), 99L), 99L));

        assertEquals("地点状态取值不合法：BAD", e.getMessage());
        verify(siteMapper, never()).insert(any(ScmSupplierSite.class));
    }

    @Test
    void createRejectsClosedStatus()
    {
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.create(fullRequest(5L, "CLOSED", List.of(), 99L), 99L));

        assertEquals("新建供应商地点状态只能是草稿、待审核或启用", e.getMessage());
        verify(siteMapper, never()).insert(any(ScmSupplierSite.class));
    }

    @Test
    void createRejectsDuplicateUsageCodes()
    {
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.create(fullRequest(5L, null,
                        List.of(new UsageSelection("office", 0), new UsageSelection("OFFICE", 1)), 99L), 99L));

        assertEquals("同一地点的用途不能重复", e.getMessage());
        verify(siteMapper, never()).insert(any(ScmSupplierSite.class));
    }

    @Test
    void createRejectsUnknownUsageCode()
    {
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.create(fullRequest(5L, null,
                        List.of(new UsageSelection("BANK", 0)), 99L), 99L));

        assertEquals("地点用途编码取值不合法：BANK", e.getMessage());
        verify(siteMapper, never()).insert(any(ScmSupplierSite.class));
    }

    @Test
    void createActiveSiteRequiresActiveSupplier()
    {
        when(supplierMapper.selectByIdForUpdate(6L)).thenReturn(supplier(6L, "SUSPENDED"));

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.create(fullRequest(6L, "ACTIVE",
                        List.of(new UsageSelection("OFFICE", 1)), 99L), 99L));

        assertEquals("供应商合作关系未生效，不能启用地点", e.getMessage());
        verify(siteMapper, never()).insert(any(ScmSupplierSite.class));
    }

    @Test
    void createActiveSiteRequiresAtLeastOneUsage()
    {
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.create(fullRequest(5L, "ACTIVE", List.of(), 99L), 99L));

        assertEquals("启用地点必须至少设置一个有效用途", e.getMessage());
        verify(siteMapper, never()).insert(any(ScmSupplierSite.class));
    }

    @Test
    void createActiveSiteRequiresCompleteAddress()
    {
        ScmSupplierSiteDtos.SaveRequest request = new ScmSupplierSiteDtos.SaveRequest(
                5L, "杭州一号仓", "CN", null, null, null, null,
                null, null, null, null, "ACTIVE",
                List.of(new UsageSelection("OFFICE", 1)), null, null);

        ServiceException e = assertThrows(ServiceException.class, () -> service.create(request, 99L));

        assertEquals("启用地点必须填写完整地址信息", e.getMessage());
        verify(siteMapper, never()).insert(any(ScmSupplierSite.class));
    }

    @Test
    void createRejectsOutOfRangeLongitude()
    {
        ScmSupplierSiteDtos.SaveRequest request = new ScmSupplierSiteDtos.SaveRequest(
                5L, "杭州一号仓", "CN", "浙江", "杭州", "余杭", "文一西路1号",
                new BigDecimal("180.00000001"), new BigDecimal("30.12345678"), null, null, null,
                List.of(), null, null);

        ServiceException e = assertThrows(ServiceException.class, () -> service.create(request, 99L));

        assertEquals("经度必须在-180到180之间", e.getMessage());
        verify(siteMapper, never()).insert(any(ScmSupplierSite.class));
    }

    @Test
    void createRejectsCoordinateWithMoreThanEightScale()
    {
        ScmSupplierSiteDtos.SaveRequest request = new ScmSupplierSiteDtos.SaveRequest(
                5L, "杭州一号仓", "CN", "浙江", "杭州", "余杭", "文一西路1号",
                new BigDecimal("120.123456789"), new BigDecimal("30.12345678"), null, null, null,
                List.of(), null, null);

        ServiceException e = assertThrows(ServiceException.class, () -> service.create(request, 99L));

        assertEquals("经度最多保留8位小数", e.getMessage());
        verify(siteMapper, never()).insert(any(ScmSupplierSite.class));
    }

    @Test
    void createMapsDuplicateKeyToConflict()
    {
        when(siteMapper.insert(any(ScmSupplierSite.class))).thenThrow(new DuplicateKeyException("uk_supplier_site_code"));

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.create(fullRequest(5L, null, List.of(), 99L), 99L));

        assertEquals(HttpStatus.CONFLICT, e.getCode());
        assertEquals("地点编码或用途关系冲突，请刷新后重试", e.getMessage());
        verify(usageMapper, never()).insert(any(ScmSupplierSiteUsage.class));
        verify(versionMapper, never()).insert(any(ScmSupplierSiteVersion.class));
    }

    @Test
    void updateDraftToActiveIncrementsVersionAndRecordsSnapshot()
    {
        ScmSupplierSite existing = site(10L, 5L, "DRAFT", 1);
        ScmSupplierSiteUsage office = usage(201L, 10L, "OFFICE", 0, 1);
        when(siteMapper.selectById(10L)).thenReturn(existing);
        when(siteMapper.selectByIdForUpdate(10L)).thenReturn(existing);
        when(usageMapper.selectList(any())).thenReturn(List.of(office));
        when(siteMapper.updateById(any(ScmSupplierSite.class))).thenReturn(1);
        when(usageMapper.insert(any(ScmSupplierSiteUsage.class))).thenReturn(1);

        Long oldVersionId = existing.getCurrentVersionId();
        SiteVO vo = service.update(10L, request(5L, "ACTIVE",
                List.of(new UsageSelection("OFFICE", 0), new UsageSelection("WAREHOUSE", 0)),
                1, "补充地址并启用", null), 99L);

        assertEquals("ACTIVE", existing.getStatus());
        assertEquals(2, existing.getVersion());
        assertNotNull(existing.getCurrentVersionId());
        assertNotEquals(oldVersionId, existing.getCurrentVersionId());
        assertNotNull(existing.getUpdatedAt());
        assertEquals(2, vo.usages().size());
        assertEquals("OFFICE", vo.usages().get(0).usageCode());
        assertEquals("WAREHOUSE", vo.usages().get(1).usageCode());
        verify(usageMapper, never()).expireById(anyLong(), any());
        verify(usageMapper, times(1)).insert(any(ScmSupplierSiteUsage.class));

        ArgumentCaptor<ScmSupplierSiteVersion> versionCaptor = ArgumentCaptor.forClass(ScmSupplierSiteVersion.class);
        verify(versionMapper).insert(versionCaptor.capture());
        ScmSupplierSiteVersion version = versionCaptor.getValue();
        assertEquals(existing.getCurrentVersionId(), version.getId());
        assertEquals(2, version.getVersionNo());
        assertEquals("补充地址并启用", version.getChangeReason());
        assertTrue(version.getSiteSnapshot().contains("\"version\":2"));
        assertTrue(version.getSiteSnapshot().contains("\"status\":\"ACTIVE\""));
        assertTrue(version.getSiteSnapshot().contains("\"usageCode\":\"WAREHOUSE\""));
    }

    @Test
    void updateChangingPrimaryUsageExpiresOldRowAndInsertsNewCurrentRow()
    {
        ScmSupplierSite existing = site(10L, 5L, "DRAFT", 1);
        ScmSupplierSiteUsage warehouse = usage(201L, 10L, "WAREHOUSE", 0, 1);
        when(siteMapper.selectById(10L)).thenReturn(existing);
        when(siteMapper.selectByIdForUpdate(10L)).thenReturn(existing);
        when(usageMapper.selectList(any())).thenReturn(List.of(warehouse));
        when(siteMapper.updateById(any(ScmSupplierSite.class))).thenReturn(1);
        when(usageMapper.insert(any(ScmSupplierSiteUsage.class))).thenReturn(1);

        SiteVO vo = service.update(10L, request(5L, null,
                List.of(new UsageSelection("WAREHOUSE", 1)), 1, null, null), 99L);

        verify(usageMapper).expireById(eq(201L), any(LocalDateTime.class));
        ArgumentCaptor<ScmSupplierSiteUsage> usageCaptor = ArgumentCaptor.forClass(ScmSupplierSiteUsage.class);
        verify(usageMapper).insert(usageCaptor.capture());
        ScmSupplierSiteUsage inserted = usageCaptor.getValue();
        assertNotEquals(201L, inserted.getId());
        assertEquals("WAREHOUSE", inserted.getUsageCode());
        assertEquals(1, inserted.getIsPrimary());
        assertEquals(1, inserted.getIsCurrent());
        assertNull(inserted.getExpireAt());
        assertEquals(1, vo.usages().size());
        assertEquals(1, vo.usages().get(0).isPrimary());
        assertNotEquals(201L, vo.usages().get(0).id());
    }

    @Test
    void updateRemovingUsageExpiresRowAndKeepsHistory()
    {
        ScmSupplierSite existing = site(10L, 5L, "DRAFT", 1);
        ScmSupplierSiteUsage office = usage(201L, 10L, "OFFICE", 1, 1);
        ScmSupplierSiteUsage warehouse = usage(202L, 10L, "WAREHOUSE", 0, 1);
        when(siteMapper.selectById(10L)).thenReturn(existing);
        when(siteMapper.selectByIdForUpdate(10L)).thenReturn(existing);
        when(usageMapper.selectList(any())).thenReturn(List.of(office, warehouse));
        when(siteMapper.updateById(any(ScmSupplierSite.class))).thenReturn(1);

        SiteVO vo = service.update(10L, request(5L, null,
                List.of(new UsageSelection("OFFICE", 1)), 1, null, null), 99L);

        verify(usageMapper).expireById(eq(202L), any(LocalDateTime.class));
        verify(usageMapper, never()).expireById(eq(201L), any());
        verify(usageMapper, never()).insert(any(ScmSupplierSiteUsage.class));
        assertEquals(1, vo.usages().size());
        assertEquals("OFFICE", vo.usages().get(0).usageCode());
    }

    @Test
    void updateWithNullUsagesKeepsCurrentUsagesWithoutRewrite()
    {
        ScmSupplierSite existing = site(10L, 5L, "ACTIVE", 1);
        ScmSupplierSiteUsage office = usage(201L, 10L, "OFFICE", 1, 1);
        when(siteMapper.selectById(10L)).thenReturn(existing);
        when(siteMapper.selectByIdForUpdate(10L)).thenReturn(existing);
        when(usageMapper.selectList(any())).thenReturn(List.of(office));
        when(siteMapper.updateById(any(ScmSupplierSite.class))).thenReturn(1);

        SiteVO vo = service.update(10L, request(5L, null, null, 1, null, null), 99L);

        assertEquals(1, vo.usages().size());
        assertEquals(201L, vo.usages().get(0).id());
        verify(usageMapper, never()).expireById(anyLong(), any());
        verify(usageMapper, never()).insert(any(ScmSupplierSiteUsage.class));
        verify(versionMapper).insert(any(ScmSupplierSiteVersion.class));
    }

    @Test
    void updateRejectsClosedSite()
    {
        ScmSupplierSite existing = site(10L, 5L, "CLOSED", 1);
        when(siteMapper.selectById(10L)).thenReturn(existing);
        when(siteMapper.selectByIdForUpdate(10L)).thenReturn(existing);

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.update(10L, request(5L, null, null, 1, null, null), 99L));

        assertEquals(HttpStatus.CONFLICT, e.getCode());
        assertEquals("已关闭的供应商地点不允许修改", e.getMessage());
        verify(siteMapper, never()).updateById(any(ScmSupplierSite.class));
    }

    @Test
    void updateRejectsSupplierOwnershipMismatch()
    {
        ScmSupplierSite existing = site(10L, 5L, "DRAFT", 1);
        when(siteMapper.selectById(10L)).thenReturn(existing);

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.update(10L, request(6L, null, null, 1, null, null), 99L));

        assertEquals("地点归属于其他供应商", e.getMessage());
        verify(siteMapper, never()).selectByIdForUpdate(anyLong());
        verify(siteMapper, never()).updateById(any(ScmSupplierSite.class));
    }

    @Test
    void updateRejectsMissingSiteWithNotFound()
    {
        when(siteMapper.selectById(404L)).thenReturn(null);

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.update(404L, request(5L, null, null, 1, null, null), 99L));

        assertEquals(HttpStatus.NOT_FOUND, e.getCode());
        verify(siteMapper, never()).updateById(any(ScmSupplierSite.class));
    }

    @Test
    void updateRejectsMissingVersion()
    {
        ScmSupplierSite existing = site(10L, 5L, "DRAFT", 1);
        when(siteMapper.selectById(10L)).thenReturn(existing);
        when(siteMapper.selectByIdForUpdate(10L)).thenReturn(existing);

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.update(10L, request(5L, null, null, null, null, null), 99L));

        assertEquals(HttpStatus.CONFLICT, e.getCode());
        assertTrue(e.getMessage().contains("请求缺少供应商地点的版本号"));
        verify(siteMapper, never()).updateById(any(ScmSupplierSite.class));
    }

    @Test
    void updateRejectsStaleVersionWithConflict()
    {
        ScmSupplierSite existing = site(10L, 5L, "DRAFT", 2);
        when(siteMapper.selectById(10L)).thenReturn(existing);
        when(siteMapper.selectByIdForUpdate(10L)).thenReturn(existing);

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.update(10L, request(5L, null, null, 1, null, null), 99L));

        assertEquals(HttpStatus.CONFLICT, e.getCode());
        assertEquals("供应商地点已被他人修改，请刷新后重试", e.getMessage());
        verify(siteMapper, never()).updateById(any(ScmSupplierSite.class));
    }

    @Test
    void updateRejectsInvalidStatusTransition()
    {
        ScmSupplierSite existing = site(10L, 5L, "ACTIVE", 1);
        when(siteMapper.selectById(10L)).thenReturn(existing);
        when(siteMapper.selectByIdForUpdate(10L)).thenReturn(existing);

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.update(10L, request(5L, "DRAFT", null, 1, null, null), 99L));

        assertEquals(HttpStatus.CONFLICT, e.getCode());
        assertEquals("供应商地点状态不允许从ACTIVE变更为DRAFT", e.getMessage());
        verify(siteMapper, never()).updateById(any(ScmSupplierSite.class));
    }

    @Test
    void updateClosingSiteExpiresAllCurrentUsages()
    {
        ScmSupplierSite existing = site(10L, 5L, "ACTIVE", 1);
        ScmSupplierSiteUsage office = usage(201L, 10L, "OFFICE", 1, 1);
        when(siteMapper.selectById(10L)).thenReturn(existing);
        when(siteMapper.selectByIdForUpdate(10L)).thenReturn(existing);
        when(usageMapper.selectList(any())).thenReturn(List.of(office));
        when(siteMapper.updateById(any(ScmSupplierSite.class))).thenReturn(1);
        when(usageMapper.expireCurrentBySite(eq(10L), any(LocalDateTime.class))).thenReturn(1);

        SiteVO vo = service.update(10L, request(5L, "CLOSED", null, 1, "停止使用", null), 99L);

        assertEquals("CLOSED", vo.status());
        assertTrue(vo.usages().isEmpty());
        verify(usageMapper).expireCurrentBySite(eq(10L), any(LocalDateTime.class));
        verify(usageMapper, never()).insert(any(ScmSupplierSiteUsage.class));
        ArgumentCaptor<ScmSupplierSiteVersion> versionCaptor = ArgumentCaptor.forClass(ScmSupplierSiteVersion.class);
        verify(versionMapper).insert(versionCaptor.capture());
        assertTrue(versionCaptor.getValue().getSiteSnapshot().contains("\"usages\":[]"));
    }

    @Test
    void updateRejectsUsagesWhenClosingSite()
    {
        ScmSupplierSite existing = site(10L, 5L, "ACTIVE", 1);
        when(siteMapper.selectById(10L)).thenReturn(existing);
        when(siteMapper.selectByIdForUpdate(10L)).thenReturn(existing);

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.update(10L, request(5L, "CLOSED",
                        List.of(new UsageSelection("OFFICE", 1)), 1, null, null), 99L));

        assertEquals("关闭地点时不能设置用途", e.getMessage());
        verify(siteMapper, never()).updateById(any(ScmSupplierSite.class));
        verify(usageMapper, never()).expireCurrentBySite(anyLong(), any());
    }

    @Test
    void updateRejectsActivationWhenSupplierNotActive()
    {
        ScmSupplierSite existing = site(10L, 6L, "DRAFT", 1);
        when(supplierMapper.selectByIdForUpdate(6L)).thenReturn(supplier(6L, "SUSPENDED"));
        when(siteMapper.selectById(10L)).thenReturn(existing);
        when(siteMapper.selectByIdForUpdate(10L)).thenReturn(existing);
        when(usageMapper.selectList(any())).thenReturn(List.of(usage(201L, 10L, "OFFICE", 1, 1)));

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.update(10L, request(null, "ACTIVE", null, 1, null, null), 99L));

        assertEquals("供应商合作关系未生效，不能启用地点", e.getMessage());
        verify(siteMapper, never()).updateById(any(ScmSupplierSite.class));
    }

    @Test
    void updateActiveSiteRejectsClearingRequiredAddress()
    {
        ScmSupplierSite existing = site(10L, 5L, "ACTIVE", 1);
        when(siteMapper.selectById(10L)).thenReturn(existing);
        when(siteMapper.selectByIdForUpdate(10L)).thenReturn(existing);
        when(usageMapper.selectList(any())).thenReturn(List.of(usage(201L, 10L, "OFFICE", 1, 1)));
        ScmSupplierSiteDtos.SaveRequest request = new ScmSupplierSiteDtos.SaveRequest(
                null, "杭州一号仓", "CN", "浙江", "杭州", "余杭", null,
                null, null, null, null, null, null, 1, null);

        ServiceException e = assertThrows(ServiceException.class, () -> service.update(10L, request, 99L));

        assertEquals("启用地点必须填写完整地址信息", e.getMessage());
        verify(siteMapper, never()).updateById(any(ScmSupplierSite.class));
    }

    @Test
    void updateTerminatedSupplierOnlyAllowsClosing()
    {
        ScmSupplierSite existing = site(10L, 6L, "ACTIVE", 1);
        when(supplierMapper.selectByIdForUpdate(6L)).thenReturn(supplier(6L, "TERMINATED"));
        when(siteMapper.selectById(10L)).thenReturn(existing);
        when(siteMapper.selectByIdForUpdate(10L)).thenReturn(existing);
        when(usageMapper.selectList(any())).thenReturn(List.of(usage(201L, 10L, "OFFICE", 1, 1)));

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.update(10L, request(null, null, null, 1, null, null), 99L));

        assertEquals("供应商已终止合作，地点仅允许关闭", e.getMessage());
        verify(siteMapper, never()).updateById(any(ScmSupplierSite.class));
    }

    @Test
    void updateMapsZeroUpdatedRowsToConflict()
    {
        ScmSupplierSite existing = site(10L, 5L, "DRAFT", 1);
        when(siteMapper.selectById(10L)).thenReturn(existing);
        when(siteMapper.selectByIdForUpdate(10L)).thenReturn(existing);
        when(usageMapper.selectList(any())).thenReturn(List.of());
        when(siteMapper.updateById(any(ScmSupplierSite.class))).thenReturn(0);

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.update(10L, request(5L, null, null, 1, null, null), 99L));

        assertEquals(HttpStatus.CONFLICT, e.getCode());
        assertEquals("供应商地点已被他人修改或删除，请刷新后重试", e.getMessage());
        verify(versionMapper, never()).insert(any(ScmSupplierSiteVersion.class));
    }

    @Test
    void updateMapsDuplicateKeyToConflict()
    {
        ScmSupplierSite existing = site(10L, 5L, "DRAFT", 1);
        when(siteMapper.selectById(10L)).thenReturn(existing);
        when(siteMapper.selectByIdForUpdate(10L)).thenReturn(existing);
        when(usageMapper.selectList(any())).thenReturn(List.of());
        when(siteMapper.updateById(any(ScmSupplierSite.class))).thenReturn(1);
        when(usageMapper.insert(any(ScmSupplierSiteUsage.class)))
                .thenThrow(new DuplicateKeyException("uk_site_usage_current"));

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.update(10L, request(5L, null,
                        List.of(new UsageSelection("OFFICE", 1)), 1, null, null), 99L));

        assertEquals(HttpStatus.CONFLICT, e.getCode());
        assertEquals("地点编码或用途关系冲突，请刷新后重试", e.getMessage());
        verify(versionMapper, never()).insert(any(ScmSupplierSiteVersion.class));
    }

    @Test
    void pageRequiresSupplierId()
    {
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.page(new Page<>(1, 10), new ScmSupplierSiteDtos.Query()));

        assertEquals("供应商ID不能为空", e.getMessage());
        verify(siteMapper, never()).selectPage(any(), any());
    }

    @Test
    void pageReturnsNotFoundWhenSupplierMissing()
    {
        when(supplierMapper.selectById(404L)).thenReturn(null);
        ScmSupplierSiteDtos.Query query = new ScmSupplierSiteDtos.Query();
        query.setSupplierId(404L);

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.page(new Page<>(1, 10), query));

        assertEquals(HttpStatus.NOT_FOUND, e.getCode());
        verify(siteMapper, never()).selectPage(any(), any());
    }

    @Test
    void pageRejectsInvalidStatusFilter()
    {
        ScmSupplierSiteDtos.Query query = new ScmSupplierSiteDtos.Query();
        query.setSupplierId(5L);
        query.setStatus("BAD");

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.page(new Page<>(1, 10), query));

        assertEquals("地点状态取值不合法：BAD", e.getMessage());
        verify(siteMapper, never()).selectPage(any(), any());
    }

    @Test
    void pageRejectsInvalidUsageFilter()
    {
        ScmSupplierSiteDtos.Query query = new ScmSupplierSiteDtos.Query();
        query.setSupplierId(5L);
        query.setUsageCode("BAD");

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.page(new Page<>(1, 10), query));

        assertEquals("地点用途编码取值不合法：BAD", e.getMessage());
        verify(siteMapper, never()).selectPage(any(), any());
    }

    @Test
    void pageReturnsEmptyWhenUsageFilterMatchesNoCurrentSite()
    {
        ScmSupplierSiteDtos.Query query = new ScmSupplierSiteDtos.Query();
        query.setSupplierId(5L);
        query.setUsageCode("WAREHOUSE");
        when(usageMapper.selectList(any())).thenReturn(List.of());

        var page = service.page(new Page<>(1, 10), query);

        assertEquals(0, page.getTotal());
        assertTrue(page.getRecords().isEmpty());
        verify(siteMapper, never()).selectPage(any(), any());
    }

    @Test
    void pageMapsSitesAndCurrentUsages()
    {
        ScmSupplierSite site = site(10L, 5L, "ACTIVE", 1);
        Page<ScmSupplierSite> result = new Page<>(1, 10, 1);
        result.setRecords(List.of(site));
        when(siteMapper.selectPage(any(), any())).thenReturn(result);
        when(usageMapper.selectList(any())).thenReturn(List.of(usage(201L, 10L, "OFFICE", 1, 1)));

        ScmSupplierSiteDtos.Query query = new ScmSupplierSiteDtos.Query();
        query.setSupplierId(5L);
        query.setKeyword(" 杭州 ");
        query.setStatus("active");
        query.setUsageCode("office");

        var page = service.page(new Page<>(1, 10), query);

        assertEquals(1, page.getTotal());
        SiteVO vo = page.getRecords().get(0);
        assertEquals(10L, vo.id());
        assertEquals(1, vo.usages().size());
        assertEquals("OFFICE", vo.usages().get(0).usageCode());
    }

    @Test
    void detailReturnsSiteAndCurrentUsages()
    {
        when(siteMapper.selectById(10L)).thenReturn(site(10L, 5L, "ACTIVE", 1));
        when(usageMapper.selectList(any())).thenReturn(List.of(usage(201L, 10L, "OFFICE", 1, 1)));

        SiteVO vo = service.detail(10L);

        assertEquals(10L, vo.id());
        assertEquals(1, vo.usages().size());
        assertEquals("OFFICE", vo.usages().get(0).usageCode());
    }

    @Test
    void detailReturnsNotFoundWhenMissing()
    {
        when(siteMapper.selectById(404L)).thenReturn(null);

        ServiceException e = assertThrows(ServiceException.class, () -> service.detail(404L));

        assertEquals(HttpStatus.NOT_FOUND, e.getCode());
        assertEquals("供应商地点不存在", e.getMessage());
    }

    @Test
    void listVersionsReturnsHistoricalVersionsInMapperOrder()
    {
        when(siteMapper.selectById(10L)).thenReturn(site(10L, 5L, "ACTIVE", 2));
        ScmSupplierSiteVersion v2 = version(301L, 10L, 2, "修改地点");
        ScmSupplierSiteVersion v1 = version(300L, 10L, 1, "新增地点");
        when(versionMapper.selectList(any())).thenReturn(List.of(v2, v1));

        List<SiteVersionVO> versions = service.listVersions(10L);

        assertEquals(2, versions.size());
        assertEquals(2, versions.get(0).versionNo());
        assertEquals("修改地点", versions.get(0).changeReason());
        assertEquals(1, versions.get(1).versionNo());
    }

    @Test
    void listUsagesReturnsMappedRows()
    {
        when(siteMapper.selectById(10L)).thenReturn(site(10L, 5L, "ACTIVE", 1));
        ScmSupplierSiteUsage current = usage(201L, 10L, "OFFICE", 1, 1);
        ScmSupplierSiteUsage history = usage(200L, 10L, "WAREHOUSE", 0, 0);
        when(usageMapper.selectList(any())).thenReturn(List.of(current, history));

        List<SiteUsageVO> usages = service.listUsages(10L, true);

        assertEquals(2, usages.size());
        assertEquals(1, usages.get(0).isCurrent());
        assertEquals(0, usages.get(1).isCurrent());
    }

    private static ScmSupplierSiteDtos.SaveRequest fullRequest(Long supplierId, String status,
            List<UsageSelection> usages, Long operatorId)
    {
        return request(supplierId, status, usages, null, null, null);
    }

    private static ScmSupplierSiteDtos.SaveRequest request(Long supplierId, String status,
            List<UsageSelection> usages, Integer version, String changeReason, Long operatorId)
    {
        return new ScmSupplierSiteDtos.SaveRequest(
                supplierId, " 杭州一号仓 ", "cn", "浙江", "杭州", "余杭", "文一西路1号",
                new BigDecimal("120.12345678"), new BigDecimal("30.12345678"),
                "李四", "0571-12345678", status, usages, version, changeReason);
    }

    private static ScmSupplier supplier(Long id, String cooperationStatus)
    {
        ScmSupplier supplier = new ScmSupplier();
        supplier.setId(id);
        supplier.setSupplierCode("SCM-SP-202612-000001");
        supplier.setSupplierName("供应商");
        supplier.setCooperationStatus(cooperationStatus);
        supplier.setDeleted(0);
        return supplier;
    }

    private static ScmSupplierSite site(Long id, Long supplierId, String status, int version)
    {
        ScmSupplierSite site = new ScmSupplierSite();
        site.setId(id);
        site.setSupplierId(supplierId);
        site.setSiteCode("SCM-ST-202612-000001");
        site.setSiteName("旧地点");
        site.setCountryCode("CN");
        site.setProvince("浙江");
        site.setCity("杭州");
        site.setAddress("旧地址");
        site.setStatus(status);
        site.setVersion(version);
        site.setCurrentVersionId(100L + version);
        site.setCreatedAt(LocalDateTime.of(2026, 12, 20, 10, 0));
        site.setUpdatedAt(LocalDateTime.of(2026, 12, 20, 10, 0));
        return site;
    }

    private static ScmSupplierSiteUsage usage(Long id, Long siteId, String code, int primary, int current)
    {
        ScmSupplierSiteUsage usage = new ScmSupplierSiteUsage();
        usage.setId(id);
        usage.setSupplierSiteId(siteId);
        usage.setUsageCode(code);
        usage.setIsPrimary(primary);
        usage.setIsCurrent(current);
        usage.setEffectiveAt(LocalDateTime.of(2026, 12, 20, 10, 0));
        usage.setExpireAt(current == 1 ? null : LocalDateTime.of(2026, 12, 21, 10, 0));
        usage.setCreatedAt(LocalDateTime.of(2026, 12, 20, 10, 0));
        return usage;
    }

    private static ScmSupplierSiteVersion version(Long id, Long siteId, int versionNo, String reason)
    {
        ScmSupplierSiteVersion version = new ScmSupplierSiteVersion();
        version.setId(id);
        version.setSupplierSiteId(siteId);
        version.setVersionNo(versionNo);
        version.setChangeReason(reason);
        version.setSiteSnapshot("{\"site\":{},\"usages\":[]}");
        version.setSnapshotSchemaVersion(1);
        version.setSnapshotDigest("a".repeat(64));
        version.setEffectiveAt(LocalDateTime.of(2026, 12, 20, 10, 0));
        version.setCreatedAt(LocalDateTime.of(2026, 12, 20, 10, 0));
        return version;
    }
}
