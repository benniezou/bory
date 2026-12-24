package com.bory.scm.supplier.source.service.impl;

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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
import com.bory.scm.supplier.master.support.ScmNumberService;
import com.bory.scm.supplier.source.domain.ScmSupplierSource;
import com.bory.scm.supplier.source.domain.ScmSupplierSourceSite;
import com.bory.scm.supplier.source.domain.ScmSupplierSourceSiteVersion;
import com.bory.scm.supplier.source.dto.ScmSupplierSourceDtos;
import com.bory.scm.supplier.source.mapper.ScmSupplierSourceMapper;
import com.bory.scm.supplier.source.mapper.ScmSupplierSourceSiteMapper;
import com.bory.scm.supplier.source.mapper.ScmSupplierSourceSiteVersionMapper;
import com.bory.scm.supplier.source.vo.ScmSupplierSourceVOs.SiteVO;
import com.bory.scm.supplier.source.vo.ScmSupplierSourceVOs.SiteVersionVO;

class ScmSupplierSourceSiteServiceImplTest
{
    private ScmSupplierSourceMapper sourceMapper;
    private ScmSupplierSourceSiteMapper siteMapper;
    private ScmSupplierSourceSiteVersionMapper versionMapper;
    private ScmNumberService numberService;
    private ScmSupplierSourceSiteServiceImpl service;

    @BeforeEach
    void setUp()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, ScmSupplierSource.class);
        TableInfoHelper.initTableInfo(assistant, ScmSupplierSourceSite.class);
        TableInfoHelper.initTableInfo(assistant, ScmSupplierSourceSiteVersion.class);
        sourceMapper = mock(ScmSupplierSourceMapper.class);
        siteMapper = mock(ScmSupplierSourceSiteMapper.class);
        versionMapper = mock(ScmSupplierSourceSiteVersionMapper.class);
        numberService = mock(ScmNumberService.class);
        when(numberService.next(eq("SCM_SOURCE_SITE"), anyLong())).thenReturn("SCM-SS-202612-000001");
        when(sourceMapper.selectById(7L)).thenReturn(source(7L, "VERIFIED", "ACTIVE"));
        when(sourceMapper.selectByIdForUpdate(7L)).thenReturn(source(7L, "VERIFIED", "ACTIVE"));
        service = new ScmSupplierSourceSiteServiceImpl(sourceMapper, siteMapper, versionMapper, numberService);
    }

    @Test
    void createDraftSiteGeneratesNumberPersistsAndWritesInitialSnapshot()
    {
        List<ScmSupplierSourceSite> inserted = new ArrayList<>();
        when(siteMapper.insert(any(ScmSupplierSourceSite.class))).thenAnswer(inv -> {
            inserted.add(inv.getArgument(0));
            return 1;
        });

        SiteVO vo = service.create(siteRequest(7L, " 苏州一号生产地点 ", "cn", "江苏", "苏州",
                "工业园区1号", "精密结构件", null, null, null, null), 99L);

        assertEquals(1, inserted.size());
        ScmSupplierSourceSite saved = inserted.get(0);
        assertNotNull(saved.getId());
        assertEquals(7L, saved.getSourceId());
        assertEquals("SCM-SS-202612-000001", saved.getSourceSiteCode());
        assertEquals("苏州一号生产地点", saved.getSourceSiteName());
        assertEquals("CN", saved.getCountryCode());
        assertEquals("精密结构件", saved.getProductionScope());
        assertEquals("UNVERIFIED", saved.getVerificationStatus());
        assertEquals("DRAFT", saved.getSiteStatus());
        assertEquals(1, saved.getVersion());
        assertNotNull(saved.getCurrentVersionId());
        assertNotNull(saved.getCreatedAt());
        verify(numberService).next("SCM_SOURCE_SITE", saved.getId());
        assertEquals("SCM-SS-202612-000001", vo.sourceSiteCode());

        ArgumentCaptor<ScmSupplierSourceSiteVersion> captor = ArgumentCaptor.forClass(ScmSupplierSourceSiteVersion.class);
        verify(versionMapper).insert(captor.capture());
        ScmSupplierSourceSiteVersion version = captor.getValue();
        assertEquals(saved.getCurrentVersionId(), version.getId());
        assertEquals(saved.getId(), version.getSourceSiteId());
        assertEquals(1, version.getVersionNo());
        assertEquals(1, version.getSnapshotSchemaVersion());
        assertEquals("新增生产地点", version.getChangeReason());
        assertTrue(version.getSiteSnapshot().contains("\"sourceSiteName\":\"苏州一号生产地点\""));
        assertTrue(version.getSiteSnapshot().contains("\"siteStatus\":\"DRAFT\""));
        assertTrue(version.getSnapshotDigest().matches("[0-9a-f]{64}"));
    }

    @Test
    void createActiveSiteSucceedsWithVerifiedSourceAndCompleteData()
    {
        SiteVO vo = service.create(siteRequest(7L, "苏州一号厂", "CN", "江苏", "苏州",
                "工业园区1号", "精密结构件", "verified", "active", null, null), 99L);

        assertEquals("ACTIVE", vo.siteStatus());
        assertEquals("VERIFIED", vo.verificationStatus());
        assertEquals(1, vo.version());
    }

    @Test
    void createRejectsMissingOperatorAndSource()
    {
        assertEquals("操作人不能为空", assertThrows(ServiceException.class,
                () -> service.create(siteRequest(7L, "厂", "CN", null, "苏州", "地址", "范围",
                        null, null, null, null), null)).getMessage());

        when(sourceMapper.selectByIdForUpdate(404L)).thenReturn(null);
        ServiceException notFound = assertThrows(ServiceException.class,
                () -> service.create(siteRequest(404L, "厂", "CN", null, "苏州", "地址", "范围",
                        null, null, null, null), 99L));
        assertEquals(HttpStatus.NOT_FOUND, notFound.getCode());
        assertEquals("生产来源主体不存在", notFound.getMessage());
        assertEquals("生产来源主体ID不能为空", assertThrows(ServiceException.class,
                () -> service.create(siteRequest(null, "厂", "CN", null, "苏州", "地址", "范围",
                        null, null, null, null), 99L)).getMessage());
        verify(siteMapper, never()).insert(any(ScmSupplierSourceSite.class));
    }

    @Test
    void createRejectsTerminatedSource()
    {
        when(sourceMapper.selectByIdForUpdate(8L)).thenReturn(source(8L, "VERIFIED", "TERMINATED"));

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.create(siteRequest(8L, "厂", "CN", null, "苏州", "地址", "范围",
                        null, null, null, null), 99L));

        assertEquals("生产来源主体已终止合作，不能新增生产地点", e.getMessage());
        verify(siteMapper, never()).insert(any(ScmSupplierSourceSite.class));
    }

    @Test
    void createRejectsInvalidStatusAndVerificationAndCountryCode()
    {
        assertEquals("生产地点状态取值不合法：BAD", assertThrows(ServiceException.class,
                () -> service.create(siteRequest(7L, "厂", "CN", null, "苏州", "地址", "范围",
                        null, "BAD", null, null), 99L)).getMessage());
        assertEquals("新建生产地点状态只能是草稿、待审核或启用", assertThrows(ServiceException.class,
                () -> service.create(siteRequest(7L, "厂", "CN", null, "苏州", "地址", "范围",
                        null, "CLOSED", null, null), 99L)).getMessage());
        assertEquals("验证状态取值不合法：BAD", assertThrows(ServiceException.class,
                () -> service.create(siteRequest(7L, "厂", "CN", null, "苏州", "地址", "范围",
                        "BAD", null, null, null), 99L)).getMessage());
        assertEquals("国家/地区代码必须为2位", assertThrows(ServiceException.class,
                () -> service.create(siteRequest(7L, "厂", "CHN", null, "苏州", "地址", "范围",
                        null, null, null, null), 99L)).getMessage());
        assertEquals("生产地点名称不能为空", assertThrows(ServiceException.class,
                () -> service.create(siteRequest(7L, "  ", "CN", null, "苏州", "地址", "范围",
                        null, null, null, null), 99L)).getMessage());
        verify(numberService, never()).next(any(), anyLong());
    }

    @Test
    void createActiveSiteRequiresVerifiedActiveSource()
    {
        when(sourceMapper.selectByIdForUpdate(7L)).thenReturn(source(7L, "PENDING", "ACTIVE"));
        assertEquals("生产来源主体未审核通过或合作未生效，不能启用生产地点",
                assertThrows(ServiceException.class, () -> service.create(siteRequest(7L, "厂", "CN", "江苏",
                        "苏州", "地址", "范围", "VERIFIED", "ACTIVE", null, null), 99L)).getMessage());

        when(sourceMapper.selectByIdForUpdate(7L)).thenReturn(source(7L, "VERIFIED", "SUSPENDED"));
        assertEquals("生产来源主体未审核通过或合作未生效，不能启用生产地点",
                assertThrows(ServiceException.class, () -> service.create(siteRequest(7L, "厂", "CN", "江苏",
                        "苏州", "地址", "范围", "VERIFIED", "ACTIVE", null, null), 99L)).getMessage());
        verify(numberService, never()).next(any(), anyLong());
        verify(siteMapper, never()).insert(any(ScmSupplierSourceSite.class));
    }

    @Test
    void createActiveSiteRequiresVerifiedSiteAndCompleteInfo()
    {
        assertEquals("生产地点验证通过后才能启用", assertThrows(ServiceException.class,
                () -> service.create(siteRequest(7L, "厂", "CN", "江苏", "苏州", "地址", "范围",
                        "UNVERIFIED", "ACTIVE", null, null), 99L)).getMessage());

        assertEquals("启用生产地点必须填写完整的国家/地区、城市、地址和生产范围",
                assertThrows(ServiceException.class, () -> service.create(siteRequest(7L, "厂", "CN", "江苏",
                        null, "地址", "范围", "VERIFIED", "ACTIVE", null, null), 99L)).getMessage());
        verify(numberService, never()).next(any(), anyLong());
        verify(siteMapper, never()).insert(any(ScmSupplierSourceSite.class));
    }

    @Test
    void createMapsDuplicateKeyToConflict()
    {
        when(siteMapper.insert(any(ScmSupplierSourceSite.class)))
                .thenThrow(new DuplicateKeyException("uk_source_site_code"));

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.create(siteRequest(7L, "厂", "CN", "江苏", "苏州", "地址", "范围",
                        null, null, null, null), 99L));

        assertEquals(HttpStatus.CONFLICT, e.getCode());
        assertEquals("生产地点编码或版本冲突，请刷新后重试", e.getMessage());
        verify(versionMapper, never()).insert(any(ScmSupplierSourceSiteVersion.class));
    }

    @Test
    void updateDraftToActiveIncrementsVersionAndRecordsSnapshot()
    {
        ScmSupplierSourceSite existing = site(10L, 7L, "DRAFT", "UNVERIFIED", 1);
        when(siteMapper.selectById(10L)).thenReturn(existing);
        when(siteMapper.selectByIdForUpdate(10L)).thenReturn(existing);
        when(siteMapper.updateById(any(ScmSupplierSourceSite.class))).thenReturn(1);
        Long oldVersionId = existing.getCurrentVersionId();

        SiteVO vo = service.update(10L, siteRequest(7L, " 苏州一号厂 ", "CN", "江苏", "苏州",
                "工业园区1号", "精密结构件", "verified", "active", 1, "补充资料并启用"), 99L);

        assertEquals("ACTIVE", existing.getSiteStatus());
        assertEquals("VERIFIED", existing.getVerificationStatus());
        assertEquals("苏州一号厂", existing.getSourceSiteName());
        assertEquals(2, existing.getVersion());
        assertNotNull(existing.getCurrentVersionId());
        assertNotEquals(oldVersionId, existing.getCurrentVersionId());
        assertEquals(2, vo.version());

        ArgumentCaptor<ScmSupplierSourceSiteVersion> captor = ArgumentCaptor.forClass(ScmSupplierSourceSiteVersion.class);
        verify(versionMapper).insert(captor.capture());
        ScmSupplierSourceSiteVersion version = captor.getValue();
        assertEquals(existing.getCurrentVersionId(), version.getId());
        assertEquals(2, version.getVersionNo());
        assertEquals("补充资料并启用", version.getChangeReason());
        assertTrue(version.getSiteSnapshot().contains("\"version\":2"));
        assertTrue(version.getSiteSnapshot().contains("\"siteStatus\":\"ACTIVE\""));
        assertTrue(version.getSiteSnapshot().contains("\"verificationStatus\":\"VERIFIED\""));
    }

    @Test
    void updateRejectsClosedSiteAndMissingSite()
    {
        ScmSupplierSourceSite closed = site(10L, 7L, "CLOSED", "VERIFIED", 1);
        when(siteMapper.selectById(10L)).thenReturn(closed);
        when(siteMapper.selectByIdForUpdate(10L)).thenReturn(closed);

        ServiceException closedError = assertThrows(ServiceException.class,
                () -> service.update(10L, siteRequest(7L, "厂", "CN", "江苏", "苏州", "地址", "范围",
                        null, null, 1, null), 99L));
        assertEquals(HttpStatus.CONFLICT, closedError.getCode());
        assertEquals("已关闭的生产地点不允许修改", closedError.getMessage());

        when(siteMapper.selectById(404L)).thenReturn(null);
        ServiceException notFound = assertThrows(ServiceException.class,
                () -> service.update(404L, siteRequest(7L, "厂", "CN", "江苏", "苏州", "地址", "范围",
                        null, null, 1, null), 99L));
        assertEquals(HttpStatus.NOT_FOUND, notFound.getCode());
        assertEquals("生产地点不存在", notFound.getMessage());
        verify(siteMapper, never()).updateById(any(ScmSupplierSourceSite.class));
    }

    @Test
    void updateRejectsOwnershipMismatch()
    {
        ScmSupplierSourceSite existing = site(10L, 7L, "DRAFT", "UNVERIFIED", 1);
        when(siteMapper.selectById(10L)).thenReturn(existing);

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.update(10L, siteRequest(8L, "厂", "CN", "江苏", "苏州", "地址", "范围",
                        null, null, 1, null), 99L));

        assertEquals("生产地点归属于其他生产来源主体", e.getMessage());
        verify(siteMapper, never()).selectByIdForUpdate(anyLong());
        verify(siteMapper, never()).updateById(any(ScmSupplierSourceSite.class));
    }

    @Test
    void updateRejectsMissingAndStaleVersion()
    {
        ScmSupplierSourceSite existing = site(10L, 7L, "DRAFT", "UNVERIFIED", 2);
        when(siteMapper.selectById(10L)).thenReturn(existing);
        when(siteMapper.selectByIdForUpdate(10L)).thenReturn(existing);

        ServiceException missing = assertThrows(ServiceException.class,
                () -> service.update(10L, siteRequest(7L, "厂", "CN", "江苏", "苏州", "地址", "范围",
                        null, null, null, null), 99L));
        assertEquals(HttpStatus.CONFLICT, missing.getCode());
        assertTrue(missing.getMessage().contains("请求缺少生产地点的版本号"));

        ServiceException stale = assertThrows(ServiceException.class,
                () -> service.update(10L, siteRequest(7L, "厂", "CN", "江苏", "苏州", "地址", "范围",
                        null, null, 1, null), 99L));
        assertEquals("生产地点已被他人修改，请刷新后重试", stale.getMessage());
        verify(siteMapper, never()).updateById(any(ScmSupplierSourceSite.class));
    }

    @Test
    void updateRejectsInvalidStatusAndVerificationTransitions()
    {
        ScmSupplierSourceSite existing = site(10L, 7L, "ACTIVE", "VERIFIED", 1);
        when(siteMapper.selectById(10L)).thenReturn(existing);
        when(siteMapper.selectByIdForUpdate(10L)).thenReturn(existing);

        ServiceException status = assertThrows(ServiceException.class,
                () -> service.update(10L, siteRequest(7L, "厂", "CN", "江苏", "苏州", "地址", "范围",
                        null, "DRAFT", 1, null), 99L));
        assertEquals("生产地点状态不允许从ACTIVE变更为DRAFT", status.getMessage());

        ServiceException verification = assertThrows(ServiceException.class,
                () -> service.update(10L, siteRequest(7L, "厂", "CN", "江苏", "苏州", "地址", "范围",
                        "UNVERIFIED", null, 1, null), 99L));
        assertEquals("生产地点验证状态不允许从VERIFIED变更为UNVERIFIED", verification.getMessage());
        verify(siteMapper, never()).updateById(any(ScmSupplierSourceSite.class));
    }

    @Test
    void updateTerminatedSourceOnlyAllowsClosing()
    {
        ScmSupplierSourceSite existing = site(10L, 7L, "ACTIVE", "VERIFIED", 1);
        when(sourceMapper.selectByIdForUpdate(7L)).thenReturn(source(7L, "VERIFIED", "TERMINATED"));
        when(siteMapper.selectById(10L)).thenReturn(existing);
        when(siteMapper.selectByIdForUpdate(10L)).thenReturn(existing);

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.update(10L, siteRequest(7L, "厂", "CN", "江苏", "苏州", "地址", "范围",
                        null, null, 1, null), 99L));
        assertEquals("生产来源主体已终止合作，生产地点仅允许关闭", e.getMessage());
        verify(siteMapper, never()).updateById(any(ScmSupplierSourceSite.class));

        when(siteMapper.updateById(any(ScmSupplierSourceSite.class))).thenReturn(1);
        SiteVO vo = service.update(10L, siteRequest(7L, "厂", "CN", "江苏", "苏州", "地址", "范围",
                null, "CLOSED", 1, "停止使用"), 99L);
        assertEquals("CLOSED", vo.siteStatus());
    }

    @Test
    void updateActiveSiteRequiresCompleteInfoAndVerifiedActiveSource()
    {
        ScmSupplierSourceSite existing = site(10L, 7L, "ACTIVE", "VERIFIED", 1);
        when(siteMapper.selectById(10L)).thenReturn(existing);
        when(siteMapper.selectByIdForUpdate(10L)).thenReturn(existing);

        ServiceException incomplete = assertThrows(ServiceException.class,
                () -> service.update(10L, siteRequest(7L, "厂", "CN", "江苏", "苏州", "地址", null,
                        null, null, 1, null), 99L));
        assertEquals("启用生产地点必须填写完整的国家/地区、城市、地址和生产范围", incomplete.getMessage());

        when(sourceMapper.selectByIdForUpdate(7L)).thenReturn(source(7L, "PENDING", "ACTIVE"));
        ServiceException sourceNotReady = assertThrows(ServiceException.class,
                () -> service.update(10L, siteRequest(7L, "厂", "CN", "江苏", "苏州", "地址", "范围",
                        null, null, 1, null), 99L));
        assertEquals("生产来源主体未审核通过或合作未生效，不能启用生产地点", sourceNotReady.getMessage());
        verify(siteMapper, never()).updateById(any(ScmSupplierSourceSite.class));
    }

    @Test
    void updateMapsZeroRowsAndDuplicateKeyToConflict()
    {
        ScmSupplierSourceSite existing = site(10L, 7L, "DRAFT", "UNVERIFIED", 1);
        when(siteMapper.selectById(10L)).thenReturn(existing);
        when(siteMapper.selectByIdForUpdate(10L)).thenReturn(existing);
        when(siteMapper.updateById(any(ScmSupplierSourceSite.class))).thenReturn(0);

        ServiceException zero = assertThrows(ServiceException.class,
                () -> service.update(10L, siteRequest(7L, "厂", "CN", "江苏", "苏州", "地址", "范围",
                        null, null, 1, null), 99L));
        assertEquals("生产地点已被他人修改或删除，请刷新后重试", zero.getMessage());
        verify(versionMapper, never()).insert(any(ScmSupplierSourceSiteVersion.class));

        when(siteMapper.updateById(any(ScmSupplierSourceSite.class))).thenThrow(new DuplicateKeyException("dup"));
        ServiceException dup = assertThrows(ServiceException.class,
                () -> service.update(10L, siteRequest(7L, "厂", "CN", "江苏", "苏州", "地址", "范围",
                        null, null, 1, null), 99L));
        assertEquals(HttpStatus.CONFLICT, dup.getCode());
        assertEquals("生产地点编码或版本冲突，请刷新后重试", dup.getMessage());
        verify(versionMapper, never()).insert(any(ScmSupplierSourceSiteVersion.class));
    }

    @Test
    void pageRequiresSourceAndValidatesFilters()
    {
        assertEquals("生产来源主体ID不能为空", assertThrows(ServiceException.class,
                () -> service.page(new Page<>(1, 10), new ScmSupplierSourceDtos.SiteQuery())).getMessage());

        when(sourceMapper.selectById(404L)).thenReturn(null);
        ScmSupplierSourceDtos.SiteQuery missing = new ScmSupplierSourceDtos.SiteQuery();
        missing.setSourceId(404L);
        ServiceException notFound = assertThrows(ServiceException.class,
                () -> service.page(new Page<>(1, 10), missing));
        assertEquals(HttpStatus.NOT_FOUND, notFound.getCode());
        assertEquals("生产来源主体不存在", notFound.getMessage());

        ScmSupplierSourceDtos.SiteQuery badStatus = new ScmSupplierSourceDtos.SiteQuery();
        badStatus.setSourceId(7L);
        badStatus.setSiteStatus("BAD");
        assertEquals("生产地点状态取值不合法：BAD",
                assertThrows(ServiceException.class, () -> service.page(new Page<>(1, 10), badStatus)).getMessage());

        ScmSupplierSourceDtos.SiteQuery badVerification = new ScmSupplierSourceDtos.SiteQuery();
        badVerification.setSourceId(7L);
        badVerification.setVerificationStatus("BAD");
        assertEquals("验证状态取值不合法：BAD",
                assertThrows(ServiceException.class, () -> service.page(new Page<>(1, 10), badVerification)).getMessage());
        verify(siteMapper, never()).selectPage(any(), any());
    }

    @Test
    void pageMapsSites()
    {
        ScmSupplierSourceSite site = site(10L, 7L, "ACTIVE", "VERIFIED", 2);
        Page<ScmSupplierSourceSite> result = new Page<>(1, 10, 1);
        result.setRecords(List.of(site));
        when(siteMapper.selectPage(any(), any())).thenReturn(result);
        ScmSupplierSourceDtos.SiteQuery query = new ScmSupplierSourceDtos.SiteQuery();
        query.setSourceId(7L);
        query.setKeyword(" 苏州 ");
        query.setSiteStatus("active");
        query.setVerificationStatus("verified");

        var page = service.page(new Page<>(1, 10), query);

        assertEquals(1, page.getTotal());
        assertEquals(10L, page.getRecords().get(0).id());
        assertEquals("SCM-SS-202612-000001", page.getRecords().get(0).sourceSiteCode());
    }

    @Test
    void detailAndVersionsRequireExistingSite()
    {
        when(siteMapper.selectById(404L)).thenReturn(null);
        ServiceException notFound = assertThrows(ServiceException.class, () -> service.detail(404L));
        assertEquals(HttpStatus.NOT_FOUND, notFound.getCode());
        assertEquals("生产地点不存在", notFound.getMessage());
        assertThrows(ServiceException.class, () -> service.listVersions(404L));

        when(siteMapper.selectById(10L)).thenReturn(site(10L, 7L, "ACTIVE", "VERIFIED", 2));
        when(versionMapper.selectList(any())).thenReturn(List.of(
                version(301L, 10L, 2, "修改生产地点"), version(300L, 10L, 1, "新增生产地点")));

        assertEquals(10L, service.detail(10L).id());
        List<SiteVersionVO> versions = service.listVersions(10L);
        assertEquals(2, versions.size());
        assertEquals(2, versions.get(0).versionNo());
        assertEquals(1, versions.get(1).versionNo());
    }

    private static ScmSupplierSourceDtos.SiteSaveRequest siteRequest(Long sourceId, String name,
            String country, String province, String city, String address, String scope,
            String verificationStatus, String siteStatus, Integer version, String changeReason)
    {
        return new ScmSupplierSourceDtos.SiteSaveRequest(sourceId, name, country, province, city,
                address, scope, verificationStatus, siteStatus, version, changeReason);
    }

    private static ScmSupplierSource source(Long id, String verificationStatus, String cooperationStatus)
    {
        ScmSupplierSource source = new ScmSupplierSource();
        source.setId(id);
        source.setSourceCode("SCM-SRC-202612-000001");
        source.setSourceName("生产来源");
        source.setSourceType("THIRD_PARTY_MANUFACTURER");
        source.setVerificationStatus(verificationStatus);
        source.setCooperationStatus(cooperationStatus);
        source.setVersion(1);
        return source;
    }

    private static ScmSupplierSourceSite site(Long id, Long sourceId, String siteStatus,
            String verificationStatus, int version)
    {
        ScmSupplierSourceSite site = new ScmSupplierSourceSite();
        site.setId(id);
        site.setSourceId(sourceId);
        site.setSourceSiteCode("SCM-SS-202612-000001");
        site.setSourceSiteName("旧生产地点");
        site.setCountryCode("CN");
        site.setProvince("江苏");
        site.setCity("苏州");
        site.setAddress("旧地址");
        site.setProductionScope("旧范围");
        site.setVerificationStatus(verificationStatus);
        site.setSiteStatus(siteStatus);
        site.setVersion(version);
        site.setCurrentVersionId(100L + version);
        site.setCreatedAt(LocalDateTime.of(2026, 12, 20, 10, 0));
        return site;
    }

    private static ScmSupplierSourceSiteVersion version(Long id, Long siteId, int versionNo, String reason)
    {
        ScmSupplierSourceSiteVersion version = new ScmSupplierSourceSiteVersion();
        version.setId(id);
        version.setSourceSiteId(siteId);
        version.setVersionNo(versionNo);
        version.setChangeReason(reason);
        version.setSiteSnapshot("{\"site\":{}}");
        version.setSnapshotSchemaVersion(1);
        version.setSnapshotDigest("a".repeat(64));
        version.setEffectiveAt(LocalDateTime.of(2026, 12, 20, 10, 0));
        version.setCreatedAt(LocalDateTime.of(2026, 12, 20, 10, 0));
        return version;
    }
}
