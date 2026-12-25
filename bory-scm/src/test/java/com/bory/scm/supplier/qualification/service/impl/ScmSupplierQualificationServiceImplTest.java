package com.bory.scm.supplier.qualification.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.springframework.dao.DuplicateKeyException;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.master.domain.ScmSupplier;
import com.bory.scm.supplier.source.domain.ScmSupplierSource;
import com.bory.scm.supplier.source.domain.ScmSupplierSourceSite;
import com.bory.scm.supplier.master.mapper.ScmSupplierMapper;
import com.bory.scm.supplier.source.mapper.ScmSupplierSourceMapper;
import com.bory.scm.supplier.source.mapper.ScmSupplierSourceSiteMapper;
import com.bory.scm.supplier.master.support.ScmNumberService;
import com.bory.scm.supplier.qualification.domain.ScmSupplierQualification;
import com.bory.scm.supplier.qualification.domain.ScmSupplierQualificationReview;
import com.bory.scm.supplier.qualification.domain.ScmSupplierQualificationScope;
import com.bory.scm.supplier.qualification.domain.ScmSupplierQualificationType;
import com.bory.scm.supplier.qualification.domain.ScmSupplierQualificationVersion;
import com.bory.scm.supplier.qualification.dto.ScmSupplierQualificationDtos.QualificationCreateRequest;
import com.bory.scm.supplier.qualification.dto.ScmSupplierQualificationDtos.QualificationQuery;
import com.bory.scm.supplier.qualification.dto.ScmSupplierQualificationDtos.ReviewRequest;
import com.bory.scm.supplier.qualification.dto.ScmSupplierQualificationDtos.VersionSaveRequest;
import com.bory.scm.supplier.qualification.dto.ScmSupplierQualificationDtos.VersionScopeInput;
import com.bory.scm.supplier.qualification.mapper.ScmSupplierQualificationMapper;
import com.bory.scm.supplier.qualification.mapper.ScmSupplierQualificationReviewMapper;
import com.bory.scm.supplier.qualification.mapper.ScmSupplierQualificationScopeMapper;
import com.bory.scm.supplier.qualification.mapper.ScmSupplierQualificationTypeMapper;
import com.bory.scm.supplier.qualification.mapper.ScmSupplierQualificationVersionMapper;
import com.bory.scm.supplier.qualification.support.ScmSupplierQualificationSnapshots;
import com.bory.scm.supplier.qualification.support.ScmSupplierQualificationSnapshots.QualificationSnapshot;
import com.bory.scm.supplier.qualification.support.ScmSupplierQualificationSnapshots.ScopeSnapshot;
import com.bory.scm.supplier.qualification.vo.ScmSupplierQualificationVOs.QualificationDetailVO;
import com.bory.scm.supplier.qualification.vo.ScmSupplierQualificationVOs.QualificationVO;
import com.bory.scm.supplier.qualification.vo.ScmSupplierQualificationVOs.ReviewVO;
import com.bory.scm.supplier.qualification.vo.ScmSupplierQualificationVOs.VersionVO;

class ScmSupplierQualificationServiceImplTest
{
    private ScmSupplierQualificationMapper qualificationMapper;
    private ScmSupplierQualificationTypeMapper typeMapper;
    private ScmSupplierQualificationVersionMapper versionMapper;
    private ScmSupplierQualificationScopeMapper scopeMapper;
    private ScmSupplierQualificationReviewMapper reviewMapper;
    private ScmSupplierMapper supplierMapper;
    private ScmSupplierSourceMapper sourceMapper;
    private ScmSupplierSourceSiteMapper sourceSiteMapper;
    private ScmNumberService numberService;
    private ScmSupplierQualificationServiceImpl service;

    private LocalDate today;
    private LocalDate future;
    private ScmSupplierQualificationType defaultType;

    @BeforeEach
    void setUp()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, ScmSupplierQualification.class);
        TableInfoHelper.initTableInfo(assistant, ScmSupplierQualificationType.class);
        TableInfoHelper.initTableInfo(assistant, ScmSupplierQualificationVersion.class);
        TableInfoHelper.initTableInfo(assistant, ScmSupplierQualificationScope.class);
        TableInfoHelper.initTableInfo(assistant, ScmSupplierQualificationReview.class);
        qualificationMapper = mock(ScmSupplierQualificationMapper.class);
        typeMapper = mock(ScmSupplierQualificationTypeMapper.class);
        versionMapper = mock(ScmSupplierQualificationVersionMapper.class);
        scopeMapper = mock(ScmSupplierQualificationScopeMapper.class);
        reviewMapper = mock(ScmSupplierQualificationReviewMapper.class);
        supplierMapper = mock(ScmSupplierMapper.class);
        sourceMapper = mock(ScmSupplierSourceMapper.class);
        sourceSiteMapper = mock(ScmSupplierSourceSiteMapper.class);
        numberService = mock(ScmNumberService.class);
        today = LocalDate.now();
        future = today.plusYears(1);
        defaultType = qualificationType(1L, "SUPPLIER", "ACTIVE", 1, 1);
        when(typeMapper.selectById(1L)).thenReturn(defaultType);
        when(numberService.next(eq("SCM_SUPPLIER_QUALIFICATION"), anyLong()))
                .thenReturn("SCM-QL-202612-000001");
        when(qualificationMapper.insert(any(ScmSupplierQualification.class))).thenReturn(1);
        when(versionMapper.insert(any(ScmSupplierQualificationVersion.class))).thenReturn(1);
        when(scopeMapper.insert(any(ScmSupplierQualificationScope.class))).thenReturn(1);
        when(reviewMapper.insert(any(ScmSupplierQualificationReview.class))).thenReturn(1);
        when(qualificationMapper.updateById(any(ScmSupplierQualification.class))).thenReturn(1);
        when(versionMapper.updateById(any(ScmSupplierQualificationVersion.class))).thenReturn(1);
        service = new ScmSupplierQualificationServiceImpl(qualificationMapper, typeMapper, versionMapper,
                scopeMapper, reviewMapper, supplierMapper, sourceMapper, sourceSiteMapper, numberService);
    }

    @Test
    void createCreatesPendingQualificationAndFirstDraftVersionWithSnapshot()
    {
        when(supplierMapper.selectById(10L)).thenReturn(mock(ScmSupplier.class));

        QualificationDetailVO detail = service.create(new QualificationCreateRequest(" supplier ", 10L, 1L,
                " 营业执照 ",
                versionRequest(" CERT-001 ", " 市场监管局 ", today.minusYears(1), today, future, 500L,
                        List.of(scope("material_category", 77L, null, null, null),
                                scope("supply_scope", null, null, " wholesale ", null)))), 99L);

        ArgumentCaptor<ScmSupplierQualification> qualCap =
                ArgumentCaptor.forClass(ScmSupplierQualification.class);
        ArgumentCaptor<ScmSupplierQualificationVersion> versionCap =
                ArgumentCaptor.forClass(ScmSupplierQualificationVersion.class);
        verify(qualificationMapper).insert(qualCap.capture());
        verify(versionMapper).insert(versionCap.capture());
        ScmSupplierQualification savedQual = qualCap.getValue();
        ScmSupplierQualificationVersion savedVersion = versionCap.getValue();

        assertNotNull(savedQual.getId());
        assertEquals("SCM-QL-202612-000001", savedQual.getQualificationCode());
        assertEquals("SUPPLIER", savedQual.getOwnerType());
        assertEquals(10L, savedQual.getOwnerId());
        assertEquals(1L, savedQual.getQualificationTypeId());
        assertEquals("营业执照", savedQual.getQualificationName());
        assertEquals("CERT-001", savedQual.getCertificateNo());
        assertEquals("市场监管局", savedQual.getIssuingAuthority());
        assertEquals(today.minusYears(1), savedQual.getIssueDate());
        assertNull(savedQual.getFirstSubmitAt());
        assertNull(savedQual.getCurrentVersionId());
        assertEquals("PENDING", savedQual.getQualificationStatus());
        assertNotNull(savedQual.getCreatedAt());
        assertNotNull(savedQual.getUpdatedAt());
        verify(numberService).next("SCM_SUPPLIER_QUALIFICATION", savedQual.getId());

        assertNotNull(savedVersion.getId());
        assertEquals(savedQual.getId(), savedVersion.getQualificationId());
        assertEquals(1, savedVersion.getVersionNo());
        assertEquals("CERT-001", savedVersion.getCertificateNo());
        assertEquals("市场监管局", savedVersion.getIssuingAuthority());
        assertEquals(today.minusYears(1), savedVersion.getIssueDate());
        assertEquals(today, savedVersion.getEffectiveDate());
        assertEquals(future, savedVersion.getExpireDate());
        assertEquals(500L, savedVersion.getFileId());
        assertEquals(1, savedVersion.getSnapshotSchemaVersion());
        assertNotNull(savedVersion.getSnapshotDigest());
        assertEquals(64, savedVersion.getSnapshotDigest().length());
        assertTrue(savedVersion.getQualificationSnapshot().contains("\"qualificationCode\":\"SCM-QL-202612-000001\""));
        assertTrue(savedVersion.getQualificationSnapshot().contains("WHOLESALE"));
        assertEquals("DRAFT", savedVersion.getReviewStatus());
        assertEquals("PENDING", savedVersion.getVersionStatus());
        assertNull(savedVersion.getSubmittedAt());
        assertNull(savedVersion.getEffectiveAt());
        assertEquals(99L, savedVersion.getCreatedBy());
        assertNotNull(savedVersion.getCreatedAt());
        assertEquals(2, ScmSupplierQualificationSnapshots.parseScopes(
                savedVersion.getQualificationSnapshot()).size());
        verify(scopeMapper, never()).insert(any(ScmSupplierQualificationScope.class));
        verify(reviewMapper, never()).insert(any(ScmSupplierQualificationReview.class));

        assertEquals("SCM-QL-202612-000001", detail.qualification().qualificationCode());
        assertEquals("PENDING", detail.qualification().qualificationStatus());
        assertNull(detail.qualification().currentVersionId());
        assertNotNull(detail.currentVersion());
        assertEquals(1, detail.currentVersion().versionNo());
        assertEquals("DRAFT", detail.currentVersion().reviewStatus());
        assertEquals(2, detail.currentVersion().scopes().size());
    }

    @Test
    void createSupportsAllOwnerTypesAndValidatesOwnerAndType()
    {
        when(sourceMapper.selectById(20L)).thenReturn(mock(ScmSupplierSource.class));
        ScmSupplierQualificationType sourceType = qualificationType(2L, "SOURCE", "ACTIVE", 1, 1);
        when(typeMapper.selectById(2L)).thenReturn(sourceType);
        QualificationDetailVO sourceDetail = service.create(createRequest("SOURCE", 20L, 2L,
                versionRequest("CERT-S", "机构", today, today, future, 501L, List.of(scope("all", null, null, null, null)))),
                99L);
        assertEquals("SOURCE", sourceDetail.qualification().ownerType());

        when(sourceSiteMapper.selectById(30L)).thenReturn(mock(ScmSupplierSourceSite.class));
        ScmSupplierQualificationType siteType = qualificationType(3L, "SOURCE_SITE", "ACTIVE", 0, 0);
        when(typeMapper.selectById(3L)).thenReturn(siteType);
        QualificationDetailVO siteDetail = service.create(createRequest("SOURCE_SITE", 30L, 3L,
                versionRequest("CERT-SITE", "机构", today, today, null, 502L, List.of(scope("all", null, null, null, null)))),
                99L);
        assertEquals("SOURCE_SITE", siteDetail.qualification().ownerType());

        when(supplierMapper.selectById(10L)).thenReturn(null);
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ServiceException.class,
                () -> service.create(createRequest("SUPPLIER", 10L, 1L, validVersionRequest()), 99L)).getCode());

        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ServiceException.class,
                () -> service.create(createRequest("SUPPLIER", 10L, 999L, validVersionRequest()), 99L)).getCode());

        when(supplierMapper.selectById(10L)).thenReturn(mock(ScmSupplier.class));
        QualificationCreateRequest mismatch = new QualificationCreateRequest("SUPPLIER", 10L, 2L,
                "营业执照", validVersionRequest());
        assertThrows(ServiceException.class, () -> service.create(mismatch, 99L));

        ScmSupplierQualificationType inactiveType = qualificationType(4L, "SUPPLIER", "INACTIVE", 1, 1);
        when(typeMapper.selectById(4L)).thenReturn(inactiveType);
        assertThrows(ServiceException.class, () -> service.create(new QualificationCreateRequest("SUPPLIER",
                10L, 4L, "营业执照", validVersionRequest()), 99L));
        verify(qualificationMapper, times(2)).insert(any(ScmSupplierQualification.class));
    }

    @Test
    void createRejectsInvalidRequestsAndScopes()
    {
        when(supplierMapper.selectById(10L)).thenReturn(mock(ScmSupplier.class));

        assertEquals("资质归属主体类型取值不合法：BAD", assertThrows(ServiceException.class,
                () -> service.create(createRequest("BAD", 10L, 1L, validVersionRequest()), 99L)).getMessage());
        assertEquals("资质名称不能为空", assertThrows(ServiceException.class,
                () -> service.create(new QualificationCreateRequest("SUPPLIER", 10L, 1L, " ",
                        validVersionRequest()), 99L)).getMessage());
        assertEquals("资质版本资料不能为空", assertThrows(ServiceException.class,
                () -> service.create(new QualificationCreateRequest("SUPPLIER", 10L, 1L, "营业执照",
                        null), 99L)).getMessage());
        assertEquals("证据文件ID不能为空", assertThrows(ServiceException.class,
                () -> service.create(createRequest("SUPPLIER", 10L, 1L, new VersionSaveRequest("CERT",
                        "机构", today, today, future, null, List.of(scope("all", null, null, null, null)))), 99L))
                        .getMessage());
        assertEquals("失效日期必须晚于生效日期", assertThrows(ServiceException.class,
                () -> service.create(createRequest("SUPPLIER", 10L, 1L, versionRequest("CERT", "机构",
                        today, today, today, 500L, List.of(scope("all", null, null, null, null)))), 99L))
                        .getMessage());
        assertEquals("适用范围类型取值不合法：BAD", assertThrows(ServiceException.class,
                () -> service.create(createRequest("SUPPLIER", 10L, 1L, versionRequest("CERT", "机构",
                        today, today, future, 500L, List.of(scope("bad", null, null, null, null)))), 99L))
                        .getMessage());
        assertEquals("ALL 适用范围不能指定具体范围", assertThrows(ServiceException.class,
                () -> service.create(createRequest("SUPPLIER", 10L, 1L, versionRequest("CERT", "机构",
                        today, today, future, 500L, List.of(scope("ALL", 1L, null, null, null)))), 99L))
                        .getMessage());
        assertEquals("物料ID不能为空", assertThrows(ServiceException.class,
                () -> service.create(createRequest("SUPPLIER", 10L, 1L, versionRequest("CERT", "机构",
                        today, today, future, 500L, List.of(scope("MATERIAL", null, null, null, null)))), 99L))
                        .getMessage());
        assertEquals("物料分类ID不能为空", assertThrows(ServiceException.class,
                () -> service.create(createRequest("SUPPLIER", 10L, 1L, versionRequest("CERT", "机构",
                        today, today, future, 500L, List.of(scope("MATERIAL_CATEGORY", null, null, null, null)))), 99L))
                        .getMessage());
        assertEquals("来源场地ID不能为空", assertThrows(ServiceException.class,
                () -> service.create(createRequest("SUPPLIER", 10L, 1L, versionRequest("CERT", "机构",
                        today, today, future, 500L, List.of(scope("SOURCE_SITE", null, null, null, null)))), 99L))
                        .getMessage());
        assertEquals("供货范围编码不能为空", assertThrows(ServiceException.class,
                () -> service.create(createRequest("SUPPLIER", 10L, 1L, versionRequest("CERT", "机构",
                        today, today, future, 500L, List.of(scope("SUPPLY_SCOPE", null, null, null, null)))), 99L))
                        .getMessage());
        VersionScopeInput dup = scope("ALL", null, null, null, null);
        assertEquals("资质适用范围不能重复", assertThrows(ServiceException.class,
                () -> service.create(createRequest("SUPPLIER", 10L, 1L, versionRequest("CERT", "机构",
                        today, today, future, 500L, List.of(dup, dup))), 99L)).getMessage());

        when(sourceSiteMapper.selectById(88L)).thenReturn(null);
        assertThrows(ServiceException.class, () -> service.create(createRequest("SUPPLIER", 10L, 1L,
                versionRequest("CERT", "机构", today, today, future, 500L,
                        List.of(scope("SOURCE_SITE", null, null, null, 88L)))), 99L));
        verify(qualificationMapper, never()).insert(any(ScmSupplierQualification.class));
    }

    @Test
    void createConvertsDuplicateQualificationCodeToConflict()
    {
        when(supplierMapper.selectById(10L)).thenReturn(mock(ScmSupplier.class));
        when(qualificationMapper.insert(any(ScmSupplierQualification.class)))
                .thenThrow(new DuplicateKeyException("dup"));

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.create(createRequest("SUPPLIER", 10L, 1L, validVersionRequest()), 99L));
        assertEquals(HttpStatus.CONFLICT, e.getCode());
        verify(versionMapper, never()).insert(any(ScmSupplierQualificationVersion.class));
    }

    @Test
    void detailAndReadMethodsLoadExpectedData()
    {
        ScmSupplierQualification qual = qualification(100L, "ACTIVE", 900L);
        ScmSupplierQualificationVersion current = storedVersion(100L, 900L, 1, "APPROVED", "ACTIVE",
                "CERT-1", "机构", today.minusDays(10), today.minusDays(5), future,
                List.of(new ScopeSnapshot("MATERIAL_CATEGORY", 77L, null, null, null)));
        when(qualificationMapper.selectById(100L)).thenReturn(qual);
        when(versionMapper.selectById(900L)).thenReturn(current);
        when(scopeMapper.selectByQualificationId(100L)).thenReturn(List.of(activeScope(100L, "MATERIAL_CATEGORY",
                77L, null, null, null, future)));

        QualificationDetailVO detail = service.detail(100L);
        assertEquals("SCM-QL-202612-000001", detail.qualification().qualificationCode());
        assertNotNull(detail.currentVersion());
        assertEquals(900L, detail.currentVersion().id());
        assertEquals(1, detail.scopes().size());
        assertEquals("ACTIVE", detail.scopes().get(0).scopeStatus());

        assertEquals(HttpStatus.NOT_FOUND,
                assertThrows(ServiceException.class, () -> service.detail(999L)).getCode());

        ScmSupplierQualificationVersion v1 = storedVersion(100L, 901L, 2, "DRAFT", "PENDING",
                "CERT-2", "机构", today, today, future,
                List.of(new ScopeSnapshot("SUPPLY_SCOPE", null, null, "WHOLESALE", null)));
        when(qualificationMapper.selectById(100L)).thenReturn(qual);
        when(versionMapper.selectByQualificationId(100L)).thenReturn(List.of(v1, current));
        List<VersionVO> versions = service.listVersions(100L);
        assertEquals(2, versions.size());
        assertEquals(2, versions.get(0).versionNo());
        assertEquals(1, versions.get(0).scopes().size());
        assertEquals(HttpStatus.NOT_FOUND,
                assertThrows(ServiceException.class, () -> service.listVersions(999L)).getCode());

        when(versionMapper.selectById(901L)).thenReturn(v1);
        VersionVO versionVO = service.versionDetail(901L);
        assertEquals("DRAFT", versionVO.reviewStatus());
        assertEquals("WHOLESALE", versionVO.scopes().get(0).businessScopeCode());
        assertEquals(HttpStatus.NOT_FOUND,
                assertThrows(ServiceException.class, () -> service.versionDetail(999L)).getCode());

        ScmSupplierQualificationReview review = review(100L, 901L, 1, 88L, "APPROVED", "ok", null);
        when(versionMapper.selectById(900L)).thenReturn(current);
        when(reviewMapper.selectByVersionId(900L)).thenReturn(List.of(review));
        List<ReviewVO> reviews = service.listReviews(900L);
        assertEquals(1, reviews.size());
        assertEquals("APPROVED", reviews.get(0).reviewResult());
        assertEquals(HttpStatus.NOT_FOUND,
                assertThrows(ServiceException.class, () -> service.listReviews(999L)).getCode());
    }

    @Test
    void pageFiltersQualificationsAndValidatesQuery()
    {
        IPage<ScmSupplierQualification> result = new Page<>(1, 10, 1);
        result.setRecords(List.of(qualification(100L, "PENDING", null)));
        when(qualificationMapper.selectPage(any(), any())).thenReturn(result);
        QualificationQuery query = new QualificationQuery();
        query.setKeyword(" 营业 ");
        query.setOwnerType("supplier");
        query.setOwnerId(10L);
        query.setQualificationTypeId(1L);
        query.setQualificationStatus("pending");
        IPage<QualificationVO> page = service.page(new Page<>(1, 10), query);
        assertEquals(1, page.getTotal());
        assertEquals(100L, page.getRecords().get(0).id());

        query.setOwnerType("BAD");
        assertThrows(ServiceException.class, () -> service.page(new Page<>(1, 10), query));
        query.setOwnerType(null);
        query.setQualificationStatus("BAD");
        assertThrows(ServiceException.class, () -> service.page(new Page<>(1, 10), query));
    }

    @Test
    void createVersionLocksQualificationBlocksInFlightAndPersistsNextDraftVersion()
    {
        ScmSupplierQualification qual = qualification(100L, "ACTIVE", 900L);
        ScmSupplierQualificationVersion current = storedVersion(100L, 900L, 1, "APPROVED", "ACTIVE",
                "CERT-1", "机构", today.minusYears(1), today.minusYears(1), future,
                List.of(new ScopeSnapshot("ALL", null, null, null, null)));
        when(qualificationMapper.selectByIdForUpdate(100L)).thenReturn(qual);
        when(versionMapper.countInFlightByQualificationId(100L, null)).thenReturn(0);
        when(versionMapper.selectMaxVersionNo(100L)).thenReturn(1);
        when(versionMapper.selectById(900L)).thenReturn(current);

        VersionVO vo = service.createVersion(100L, versionRequest("CERT-2", "新机构", today,
                today, future.plusYears(1), 600L, List.of(scope("all", null, null, null, null))), 99L);

        ArgumentCaptor<ScmSupplierQualificationVersion> cap =
                ArgumentCaptor.forClass(ScmSupplierQualificationVersion.class);
        verify(versionMapper).insert(cap.capture());
        ScmSupplierQualificationVersion saved = cap.getValue();
        assertNotNull(saved.getId());
        assertEquals(100L, saved.getQualificationId());
        assertEquals(2, saved.getVersionNo());
        assertEquals("CERT-2", saved.getCertificateNo());
        assertEquals(future.plusYears(1), saved.getExpireDate());
        assertEquals(600L, saved.getFileId());
        assertEquals("DRAFT", saved.getReviewStatus());
        assertEquals("PENDING", saved.getVersionStatus());
        assertEquals(99L, saved.getCreatedBy());
        assertEquals(64, saved.getSnapshotDigest().length());
        assertEquals(900L, qual.getCurrentVersionId());
        assertEquals("ACTIVE", qual.getQualificationStatus());
        assertNotNull(qual.getUpdatedAt());
        assertEquals(2, vo.versionNo());
        assertEquals(1, vo.scopes().size());

        assertEquals("当前资质状态不允许新增版本", assertThrows(ServiceException.class, () -> {
            qual.setQualificationStatus("CLOSED");
            service.createVersion(100L, validVersionRequest(), 99L);
        }).getMessage());
        qual.setQualificationStatus("ACTIVE");

        when(versionMapper.countInFlightByQualificationId(100L, null)).thenReturn(1);
        ServiceException inFlight = assertThrows(ServiceException.class,
                () -> service.createVersion(100L, validVersionRequest(), 99L));
        assertEquals(HttpStatus.CONFLICT, inFlight.getCode());

        ScmSupplierQualificationType inactiveType = qualificationType(1L, "SUPPLIER", "INACTIVE", 1, 1);
        when(typeMapper.selectById(1L)).thenReturn(inactiveType);
        when(versionMapper.countInFlightByQualificationId(100L, null)).thenReturn(0);
        assertThrows(ServiceException.class,
                () -> service.createVersion(100L, validVersionRequest(), 99L));
        when(typeMapper.selectById(1L)).thenReturn(defaultType);

        when(qualificationMapper.selectByIdForUpdate(999L)).thenReturn(null);
        assertEquals(HttpStatus.NOT_FOUND,
                assertThrows(ServiceException.class, () -> service.createVersion(999L, validVersionRequest(), 99L))
                        .getCode());
        assertEquals("操作人不能为空", assertThrows(ServiceException.class,
                () -> service.createVersion(100L, validVersionRequest(), null)).getMessage());
    }

    @Test
    void createVersionConvertsDuplicateKeyToConflict()
    {
        when(qualificationMapper.selectByIdForUpdate(100L)).thenReturn(qualification(100L, "ACTIVE", null));
        when(versionMapper.countInFlightByQualificationId(100L, null)).thenReturn(0);
        when(versionMapper.selectMaxVersionNo(100L)).thenReturn(1);
        when(versionMapper.insert(any(ScmSupplierQualificationVersion.class)))
                .thenThrow(new DuplicateKeyException("dup"));
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.createVersion(100L, validVersionRequest(), 99L));
        assertEquals(HttpStatus.CONFLICT, e.getCode());
    }

    @Test
    void updateVersionOnlyEditableRebuildsSnapshotAndValidatesState()
    {
        ScmSupplierQualificationVersion draft = storedVersion(100L, 901L, 1, "RETURNED", "PENDING",
                "CERT-OLD", "旧机构", today, today, future,
                List.of(new ScopeSnapshot("ALL", null, null, null, null)));
        ScmSupplierQualification qual = qualification(100L, "ACTIVE", 900L);
        when(versionMapper.selectById(901L)).thenReturn(draft);
        when(qualificationMapper.selectByIdForUpdate(100L)).thenReturn(qual);
        when(versionMapper.selectByIdForUpdate(901L)).thenReturn(draft);

        VersionVO vo = service.updateVersion(901L, versionRequest(" CERT-NEW ", " 新机构 ", today,
                today, future.plusYears(1), 601L,
                List.of(scope("supply_scope", null, null, " retail ", null))), 99L);

        assertEquals("CERT-NEW", draft.getCertificateNo());
        assertEquals("新机构", draft.getIssuingAuthority());
        assertEquals(future.plusYears(1), draft.getExpireDate());
        assertEquals(601L, draft.getFileId());
        assertEquals("RETURNED", draft.getReviewStatus());
        assertEquals("PENDING", draft.getVersionStatus());
        assertEquals(1, ScmSupplierQualificationSnapshots.parseScopes(draft.getQualificationSnapshot()).size());
        assertEquals("SUPPLY_SCOPE", vo.scopes().get(0).scopeType());
        assertEquals("RETAIL", vo.scopes().get(0).businessScopeCode());
        verify(versionMapper).updateById(draft);

        draft.setReviewStatus("APPROVED");
        assertEquals("仅草稿或退回状态的资质版本允许修改", assertThrows(ServiceException.class,
                () -> service.updateVersion(901L, validVersionRequest(), 99L)).getMessage());
        draft.setReviewStatus("DRAFT");
        when(versionMapper.updateById(draft)).thenThrow(new DuplicateKeyException("dup"));
        assertEquals(HttpStatus.CONFLICT, assertThrows(ServiceException.class,
                () -> service.updateVersion(901L, validVersionRequest(), 99L)).getCode());

        when(versionMapper.selectById(999L)).thenReturn(null);
        assertEquals(HttpStatus.NOT_FOUND,
                assertThrows(ServiceException.class, () -> service.updateVersion(999L, validVersionRequest(), 99L))
                        .getCode());
    }

    @Test
    void submitVersionRequiresReviewAndRecordsFirstSubmitTime()
    {
        ScmSupplierQualification qual = qualification(100L, "PENDING", null);
        ScmSupplierQualificationVersion draft = storedVersion(100L, 901L, 1, "DRAFT", "PENDING",
                "CERT-1", "机构", today, today, future,
                List.of(new ScopeSnapshot("ALL", null, null, null, null)));
        when(versionMapper.selectById(901L)).thenReturn(draft);
        when(qualificationMapper.selectByIdForUpdate(100L)).thenReturn(qual);
        when(versionMapper.selectByIdForUpdate(901L)).thenReturn(draft);

        VersionVO vo = service.submitVersion(901L, 99L);

        assertEquals("SUBMITTED", draft.getReviewStatus());
        assertEquals("PENDING", draft.getVersionStatus());
        assertNotNull(draft.getSubmittedAt());
        assertNotNull(qual.getFirstSubmitAt());
        assertNotNull(qual.getUpdatedAt());
        verify(qualificationMapper).updateById(qual);
        verify(versionMapper).updateById(draft);
        verify(reviewMapper, never()).insert(any(ScmSupplierQualificationReview.class));
        assertEquals("SUBMITTED", vo.reviewStatus());
    }

    @Test
    void submitVersionAutoApprovesWhenReviewNotRequired()
    {
        ScmSupplierQualificationType noReviewType = qualificationType(1L, "SUPPLIER", "ACTIVE", 0, 1);
        when(typeMapper.selectById(1L)).thenReturn(noReviewType);
        ScmSupplierQualification qual = qualification(100L, "PENDING", null);
        qual.setFirstSubmitAt(today.minusDays(1).atStartOfDay());
        ScmSupplierQualificationVersion draft = storedVersion(100L, 901L, 1, "DRAFT", "PENDING",
                "CERT-1", "机构", today, today, future,
                List.of(new ScopeSnapshot("ALL", null, null, null, null)));
        when(versionMapper.selectById(901L)).thenReturn(draft);
        when(qualificationMapper.selectByIdForUpdate(100L)).thenReturn(qual);
        when(versionMapper.selectByIdForUpdate(901L)).thenReturn(draft);

        VersionVO vo = service.submitVersion(901L, 99L);

        assertEquals("APPROVED", draft.getReviewStatus());
        assertEquals("PENDING", draft.getVersionStatus());
        assertNotNull(draft.getSubmittedAt());
        verify(qualificationMapper, never()).updateById(any(ScmSupplierQualification.class));
        verify(reviewMapper, never()).insert(any(ScmSupplierQualificationReview.class));
        assertEquals("APPROVED", vo.reviewStatus());
    }

    @Test
    void submitVersionRejectsIncompleteDataAndInvalidState()
    {
        ScmSupplierQualification qual = qualification(100L, "PENDING", null);
        when(qualificationMapper.selectByIdForUpdate(100L)).thenReturn(qual);

        ScmSupplierQualificationVersion noCert = storedVersion(100L, 901L, 1, "DRAFT", "PENDING",
                null, "机构", today, today, future,
                List.of(new ScopeSnapshot("ALL", null, null, null, null)));
        stubSubmitVersion(noCert);
        assertEquals("证书编号不能为空", assertThrows(ServiceException.class,
                () -> service.submitVersion(901L, 99L)).getMessage());

        ScmSupplierQualificationVersion noIssuer = storedVersion(100L, 901L, 1, "DRAFT", "PENDING",
                "CERT", " ", today, today, future,
                List.of(new ScopeSnapshot("ALL", null, null, null, null)));
        stubSubmitVersion(noIssuer);
        assertEquals("发证机构不能为空", assertThrows(ServiceException.class,
                () -> service.submitVersion(901L, 99L)).getMessage());

        ScmSupplierQualificationVersion noEffective = storedVersion(100L, 901L, 1, "DRAFT", "PENDING",
                "CERT", "机构", today, null, future,
                List.of(new ScopeSnapshot("ALL", null, null, null, null)));
        stubSubmitVersion(noEffective);
        assertEquals("生效日期不能为空", assertThrows(ServiceException.class,
                () -> service.submitVersion(901L, 99L)).getMessage());

        ScmSupplierQualificationVersion noExpire = storedVersion(100L, 901L, 1, "DRAFT", "PENDING",
                "CERT", "机构", today, today, null,
                List.of(new ScopeSnapshot("ALL", null, null, null, null)));
        stubSubmitVersion(noExpire);
        assertEquals("有效期截止日期不能为空", assertThrows(ServiceException.class,
                () -> service.submitVersion(901L, 99L)).getMessage());

        ScmSupplierQualificationVersion noScopes = storedVersion(100L, 901L, 1, "DRAFT", "PENDING",
                "CERT", "机构", today, today, future, List.of());
        stubSubmitVersion(noScopes);
        assertEquals("资质适用范围不能为空", assertThrows(ServiceException.class,
                () -> service.submitVersion(901L, 99L)).getMessage());

        ScmSupplierQualificationVersion expired = storedVersion(100L, 901L, 1, "DRAFT", "PENDING",
                "CERT", "机构", today.minusYears(2), today.minusYears(2), today.minusDays(1),
                List.of(new ScopeSnapshot("ALL", null, null, null, null)));
        stubSubmitVersion(expired);
        assertEquals("证书已过期，不能提交审核", assertThrows(ServiceException.class,
                () -> service.submitVersion(901L, 99L)).getMessage());

        ScmSupplierQualificationVersion approved = storedVersion(100L, 901L, 1, "APPROVED", "PENDING",
                "CERT", "机构", today, today, future,
                List.of(new ScopeSnapshot("ALL", null, null, null, null)));
        stubSubmitVersion(approved);
        assertEquals("仅草稿或退回状态的资质版本允许提交审核", assertThrows(ServiceException.class,
                () -> service.submitVersion(901L, 99L)).getMessage());

        when(versionMapper.selectById(999L)).thenReturn(null);
        assertEquals(HttpStatus.NOT_FOUND,
                assertThrows(ServiceException.class, () -> service.submitVersion(999L, 99L)).getCode());
    }

    @Test
    void reviewVersionAppendsRoundAndUpdatesVersionWithoutActivating()
    {
        ScmSupplierQualification qual = qualification(100L, "ACTIVE", 900L);
        ScmSupplierQualificationVersion submitted = storedVersion(100L, 901L, 2, "SUBMITTED", "PENDING",
                "CERT-2", "机构", today, today, future,
                List.of(new ScopeSnapshot("ALL", null, null, null, null)));
        when(versionMapper.selectById(901L)).thenReturn(submitted);
        when(qualificationMapper.selectByIdForUpdate(100L)).thenReturn(qual);
        when(versionMapper.selectByIdForUpdate(901L)).thenReturn(submitted);
        when(reviewMapper.selectMaxRoundByVersionId(901L)).thenReturn(1);

        VersionVO vo = service.reviewVersion(901L,
                new ReviewRequest("approved", " 同意 ", null), 88L);

        ArgumentCaptor<ScmSupplierQualificationReview> cap =
                ArgumentCaptor.forClass(ScmSupplierQualificationReview.class);
        verify(reviewMapper).insert(cap.capture());
        ScmSupplierQualificationReview saved = cap.getValue();
        assertNotNull(saved.getId());
        assertEquals(100L, saved.getQualificationId());
        assertEquals(901L, saved.getQualificationVersionId());
        assertEquals(2, saved.getReviewRound());
        assertEquals(88L, saved.getReviewerId());
        assertEquals("APPROVED", saved.getReviewResult());
        assertEquals("同意", saved.getReviewComment());
        assertNull(saved.getRejectedReason());
        assertNotNull(saved.getReviewedAt());
        assertNotNull(saved.getCreatedAt());
        assertEquals("APPROVED", submitted.getReviewStatus());
        assertEquals("PENDING", submitted.getVersionStatus());
        assertNull(submitted.getEffectiveAt());
        assertEquals(900L, qual.getCurrentVersionId());
        assertEquals("ACTIVE", qual.getQualificationStatus());
        verify(versionMapper).updateById(submitted);
        verify(qualificationMapper, never()).updateById(any(ScmSupplierQualification.class));
        assertEquals("APPROVED", vo.reviewStatus());
    }

    @Test
    void reviewVersionSupportsRejectReturnedAndValidatesInput()
    {
        ScmSupplierQualification qual = qualification(100L, "ACTIVE", 900L);
        when(qualificationMapper.selectByIdForUpdate(100L)).thenReturn(qual);

        ScmSupplierQualificationVersion submitted = storedVersion(100L, 901L, 2, "SUBMITTED", "PENDING",
                "CERT-2", "机构", today, today, future,
                List.of(new ScopeSnapshot("ALL", null, null, null, null)));
        stubReview(submitted, null);
        assertEquals("驳回原因不能为空", assertThrows(ServiceException.class,
                () -> service.reviewVersion(901L, new ReviewRequest("REJECTED", "不通过", " "), 88L)).getMessage());

        stubReview(submitted, null);
        VersionVO rejected = service.reviewVersion(901L, new ReviewRequest("rejected", "不通过", "材料不符"), 88L);
        assertEquals("REJECTED", submitted.getReviewStatus());
        assertEquals("REJECTED", rejected.reviewStatus());
        ArgumentCaptor<ScmSupplierQualificationReview> rejectedCap =
                ArgumentCaptor.forClass(ScmSupplierQualificationReview.class);
        verify(reviewMapper, times(1)).insert(rejectedCap.capture());
        assertEquals("材料不符", rejectedCap.getValue().getRejectedReason());
        assertEquals(1, rejectedCap.getValue().getReviewRound());

        ScmSupplierQualificationVersion underReview = storedVersion(100L, 902L, 2, "UNDER_REVIEW", "PENDING",
                "CERT-2", "机构", today, today, future,
                List.of(new ScopeSnapshot("ALL", null, null, null, null)));
        stubReview(underReview, 3);
        VersionVO returned = service.reviewVersion(902L, new ReviewRequest("RETURNED", "补充材料", null), 88L);
        assertEquals("RETURNED", returned.reviewStatus());
        ArgumentCaptor<ScmSupplierQualificationReview> returnedCap =
                ArgumentCaptor.forClass(ScmSupplierQualificationReview.class);
        verify(reviewMapper, times(2)).insert(returnedCap.capture());
        assertEquals(4, returnedCap.getValue().getReviewRound());

        stubReview(underReview, 1);
        assertEquals("审核结果取值不合法：BAD", assertThrows(ServiceException.class,
                () -> service.reviewVersion(902L, new ReviewRequest("BAD", null, null), 88L)).getMessage());
        assertEquals("审核人不能为空", assertThrows(ServiceException.class,
                () -> service.reviewVersion(902L, new ReviewRequest("APPROVED", null, null), null)).getMessage());

        ScmSupplierQualificationVersion draft = storedVersion(100L, 903L, 1, "DRAFT", "PENDING",
                "CERT", "机构", today, today, future,
                List.of(new ScopeSnapshot("ALL", null, null, null, null)));
        stubReview(draft, null);
        assertEquals("仅已提交或审核中的资质版本允许审核", assertThrows(ServiceException.class,
                () -> service.reviewVersion(903L, new ReviewRequest("APPROVED", "ok", null), 88L)).getMessage());

        when(versionMapper.selectById(999L)).thenReturn(null);
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ServiceException.class,
                () -> service.reviewVersion(999L, new ReviewRequest("APPROVED", "ok", null), 88L)).getCode());
    }

    @Test
    void activateVersionSwitchesCurrentPointerSupersedesOldVersionAndReplacesScopes()
    {
        ScmSupplierQualification qual = qualification(100L, "ACTIVE", 900L);
        qual.setCertificateNo("OLD-CERT");
        ScmSupplierQualificationVersion oldVersion = storedVersion(100L, 900L, 1, "APPROVED", "ACTIVE",
                "OLD-CERT", "旧机构", today.minusYears(1), today.minusYears(1), future,
                List.of(new ScopeSnapshot("ALL", null, null, null, null)));
        ScmSupplierQualificationVersion newVersion = storedVersion(100L, 902L, 2, "APPROVED", "PENDING",
                "NEW-CERT", "新机构", today.minusDays(10), today.minusDays(1), future,
                List.of(new ScopeSnapshot("MATERIAL_CATEGORY", 77L, null, null, null),
                        new ScopeSnapshot("SUPPLY_SCOPE", null, null, "WHOLESALE", null)));
        when(versionMapper.selectById(902L)).thenReturn(newVersion);
        when(qualificationMapper.selectByIdForUpdate(100L)).thenReturn(qual);
        when(versionMapper.selectByIdForUpdate(902L)).thenReturn(newVersion);
        when(versionMapper.selectByIdForUpdate(900L)).thenReturn(oldVersion);

        VersionVO vo = service.activateVersion(902L, 99L);

        assertEquals("SUPERSEDED", oldVersion.getVersionStatus());
        verify(versionMapper).updateById(oldVersion);
        assertEquals("ACTIVE", newVersion.getVersionStatus());
        assertEquals("APPROVED", newVersion.getReviewStatus());
        assertNotNull(newVersion.getEffectiveAt());
        verify(versionMapper).updateById(newVersion);
        assertEquals(902L, qual.getCurrentVersionId());
        assertEquals("ACTIVE", qual.getQualificationStatus());
        assertEquals("NEW-CERT", qual.getCertificateNo());
        assertEquals("新机构", qual.getIssuingAuthority());
        assertEquals(today.minusDays(10), qual.getIssueDate());
        assertNotNull(qual.getUpdatedAt());
        verify(qualificationMapper).updateById(qual);
        verify(scopeMapper).deactivateActiveByQualificationId(eq(100L), any(LocalDateTime.class));

        ArgumentCaptor<ScmSupplierQualificationScope> scopeCap =
                ArgumentCaptor.forClass(ScmSupplierQualificationScope.class);
        verify(scopeMapper, times(2)).insert(scopeCap.capture());
        List<ScmSupplierQualificationScope> savedScopes = scopeCap.getAllValues();
        assertEquals(100L, savedScopes.get(0).getQualificationId());
        assertEquals("MATERIAL_CATEGORY", savedScopes.get(0).getScopeType());
        assertEquals(77L, savedScopes.get(0).getMaterialCategoryId());
        assertEquals("ACTIVE", savedScopes.get(0).getScopeStatus());
        assertNotNull(savedScopes.get(0).getEffectiveAt());
        assertEquals(future, savedScopes.get(0).getExpireAt().toLocalDate());
        assertEquals(23, savedScopes.get(0).getExpireAt().getHour());
        assertEquals("WHOLESALE", savedScopes.get(1).getBusinessScopeCode());
        assertNotNull(savedScopes.get(0).getId());
        assertNotNull(savedScopes.get(0).getCreatedAt());
        assertEquals("ACTIVE", vo.versionStatus());
        assertEquals(2, vo.scopes().size());
    }

    @Test
    void activateFirstVersionActivatesQualificationWithoutOldVersion()
    {
        ScmSupplierQualification qual = qualification(100L, "PENDING", null);
        ScmSupplierQualificationVersion version = storedVersion(100L, 901L, 1, "APPROVED", "PENDING",
                "CERT-1", "机构", today, today, future,
                List.of(new ScopeSnapshot("ALL", null, null, null, null)));
        when(versionMapper.selectById(901L)).thenReturn(version);
        when(qualificationMapper.selectByIdForUpdate(100L)).thenReturn(qual);
        when(versionMapper.selectByIdForUpdate(901L)).thenReturn(version);

        VersionVO vo = service.activateVersion(901L, 99L);

        assertEquals("ACTIVE", version.getVersionStatus());
        assertEquals(901L, qual.getCurrentVersionId());
        assertEquals("ACTIVE", qual.getQualificationStatus());
        verify(versionMapper, never()).selectByIdForUpdate(900L);
        verify(scopeMapper).deactivateActiveByQualificationId(eq(100L), any(LocalDateTime.class));
        verify(scopeMapper).insert(any(ScmSupplierQualificationScope.class));
        assertEquals("ACTIVE", vo.versionStatus());
    }

    @Test
    void activateVersionConvertsDuplicateActiveScopeToConflict()
    {
        ScmSupplierQualification qual = qualification(100L, "PENDING", null);
        ScmSupplierQualificationVersion version = storedVersion(100L, 901L, 1, "APPROVED", "PENDING",
                "CERT-1", "机构", today, today, future,
                List.of(new ScopeSnapshot("ALL", null, null, null, null)));
        when(versionMapper.selectById(901L)).thenReturn(version);
        when(qualificationMapper.selectByIdForUpdate(100L)).thenReturn(qual);
        when(versionMapper.selectByIdForUpdate(901L)).thenReturn(version);
        when(scopeMapper.insert(any(ScmSupplierQualificationScope.class)))
                .thenThrow(new DuplicateKeyException(
                        "Duplicate entry '100|ALL|*|*|*|*' for key "
                                + "'scm_supplier_qualification_scope.uk_qualification_scope_active'"));

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.activateVersion(901L, 99L));
        assertEquals(HttpStatus.CONFLICT, e.getCode());
        assertEquals("资质适用范围已存在，请刷新后重试", e.getMessage());
        verify(versionMapper, never()).updateById(version);
        verify(qualificationMapper, never()).updateById(qual);
    }

    @Test
    void activateVersionRejectsInvalidStateDatesAndScopes()
    {
        ScmSupplierQualification qual = qualification(100L, "ACTIVE", 900L);
        when(qualificationMapper.selectByIdForUpdate(100L)).thenReturn(qual);

        ScmSupplierQualificationVersion submitted = storedVersion(100L, 901L, 2, "SUBMITTED", "PENDING",
                "CERT", "机构", today, today, future,
                List.of(new ScopeSnapshot("ALL", null, null, null, null)));
        stubActivateVersion(submitted);
        assertEquals("仅审核通过的资质版本允许生效", assertThrows(ServiceException.class,
                () -> service.activateVersion(901L, 99L)).getMessage());

        ScmSupplierQualificationVersion active = storedVersion(100L, 901L, 2, "APPROVED", "ACTIVE",
                "CERT", "机构", today, today, future,
                List.of(new ScopeSnapshot("ALL", null, null, null, null)));
        stubActivateVersion(active);
        assertEquals("仅待生效状态的资质版本允许生效", assertThrows(ServiceException.class,
                () -> service.activateVersion(901L, 99L)).getMessage());

        ScmSupplierQualificationVersion futureEffective = storedVersion(100L, 901L, 2, "APPROVED", "PENDING",
                "CERT", "机构", today, today.plusDays(1), future,
                List.of(new ScopeSnapshot("ALL", null, null, null, null)));
        stubActivateVersion(futureEffective);
        assertEquals("资质版本尚未到生效日期", assertThrows(ServiceException.class,
                () -> service.activateVersion(901L, 99L)).getMessage());

        ScmSupplierQualificationVersion noExpire = storedVersion(100L, 901L, 2, "APPROVED", "PENDING",
                "CERT", "机构", today, today, null,
                List.of(new ScopeSnapshot("ALL", null, null, null, null)));
        stubActivateVersion(noExpire);
        assertEquals("有效期截止日期不能为空", assertThrows(ServiceException.class,
                () -> service.activateVersion(901L, 99L)).getMessage());

        ScmSupplierQualificationVersion expired = storedVersion(100L, 901L, 2, "APPROVED", "PENDING",
                "CERT", "机构", today.minusYears(2), today.minusYears(2), today.minusDays(1),
                List.of(new ScopeSnapshot("ALL", null, null, null, null)));
        stubActivateVersion(expired);
        assertEquals("资质版本已过期，不能生效", assertThrows(ServiceException.class,
                () -> service.activateVersion(901L, 99L)).getMessage());

        ScmSupplierQualificationVersion noScopes = storedVersion(100L, 901L, 2, "APPROVED", "PENDING",
                "CERT", "机构", today, today, future, List.of());
        stubActivateVersion(noScopes);
        assertEquals("资质适用范围不能为空", assertThrows(ServiceException.class,
                () -> service.activateVersion(901L, 99L)).getMessage());

        assertEquals("操作人不能为空", assertThrows(ServiceException.class,
                () -> service.activateVersion(901L, null)).getMessage());
        when(versionMapper.selectById(999L)).thenReturn(null);
        assertEquals(HttpStatus.NOT_FOUND,
                assertThrows(ServiceException.class, () -> service.activateVersion(999L, 99L)).getCode());
        verify(scopeMapper, never()).insert(any(ScmSupplierQualificationScope.class));
    }

    private void stubSubmitVersion(ScmSupplierQualificationVersion version)
    {
        when(versionMapper.selectById(version.getId())).thenReturn(version);
        when(versionMapper.selectByIdForUpdate(version.getId())).thenReturn(version);
    }

    private void stubReview(ScmSupplierQualificationVersion version, Integer maxRound)
    {
        when(versionMapper.selectById(version.getId())).thenReturn(version);
        when(versionMapper.selectByIdForUpdate(version.getId())).thenReturn(version);
        when(reviewMapper.selectMaxRoundByVersionId(version.getId())).thenReturn(maxRound);
    }

    private void stubActivateVersion(ScmSupplierQualificationVersion version)
    {
        when(versionMapper.selectById(version.getId())).thenReturn(version);
        when(versionMapper.selectByIdForUpdate(version.getId())).thenReturn(version);
    }

    private QualificationCreateRequest createRequest(String ownerType, Long ownerId, Long typeId,
            VersionSaveRequest version)
    {
        return new QualificationCreateRequest(ownerType, ownerId, typeId, "营业执照", version);
    }

    private VersionSaveRequest validVersionRequest()
    {
        return versionRequest("CERT-1", "机构", today, today, future, 500L,
                List.of(scope("ALL", null, null, null, null)));
    }

    private VersionSaveRequest versionRequest(String certificateNo, String issuingAuthority,
            LocalDate issueDate, LocalDate effectiveDate, LocalDate expireDate, Long fileId,
            List<VersionScopeInput> scopes)
    {
        return new VersionSaveRequest(certificateNo, issuingAuthority, issueDate, effectiveDate,
                expireDate, fileId, scopes);
    }

    private VersionScopeInput scope(String scopeType, Long materialCategoryId, Long materialId,
            String businessScopeCode, Long sourceSiteId)
    {
        return new VersionScopeInput(scopeType, materialCategoryId, materialId, businessScopeCode,
                sourceSiteId);
    }

    private ScmSupplierQualificationType qualificationType(Long id, String ownerType, String status,
            int requiredReview, int expiryRequired)
    {
        ScmSupplierQualificationType type = new ScmSupplierQualificationType();
        type.setId(id);
        type.setQualificationTypeCode("QL_BIZ");
        type.setQualificationTypeName("营业执照");
        type.setQualificationCategory("BUSINESS_LICENSE");
        type.setOwnerType(ownerType);
        type.setRequiredReview(requiredReview);
        type.setExpiryRequired(expiryRequired);
        type.setDefaultWarningDays(30);
        type.setDefaultExpiryAction("WARNING_ONLY");
        type.setStatus(status);
        type.setSortOrder(0);
        return type;
    }

    private ScmSupplierQualification qualification(Long id, String status, Long currentVersionId)
    {
        ScmSupplierQualification qual = new ScmSupplierQualification();
        qual.setId(id);
        qual.setQualificationCode("SCM-QL-202612-000001");
        qual.setOwnerType("SUPPLIER");
        qual.setOwnerId(10L);
        qual.setQualificationTypeId(1L);
        qual.setQualificationName("营业执照");
        qual.setCertificateNo("CERT-1");
        qual.setIssuingAuthority("机构");
        qual.setIssueDate(today.minusYears(1));
        qual.setCurrentVersionId(currentVersionId);
        qual.setQualificationStatus(status);
        qual.setCreatedAt(LocalDateTime.now());
        qual.setUpdatedAt(LocalDateTime.now());
        return qual;
    }

    private ScmSupplierQualificationVersion storedVersion(Long qualificationId, Long id, int versionNo,
            String reviewStatus, String versionStatus, String certificateNo, String issuingAuthority,
            LocalDate issueDate, LocalDate effectiveDate, LocalDate expireDate,
            List<ScopeSnapshot> scopes)
    {
        ScmSupplierQualificationVersion version = new ScmSupplierQualificationVersion();
        version.setId(id);
        version.setQualificationId(qualificationId);
        version.setVersionNo(versionNo);
        version.setCertificateNo(certificateNo);
        version.setIssuingAuthority(issuingAuthority);
        version.setIssueDate(issueDate);
        version.setEffectiveDate(effectiveDate);
        version.setExpireDate(expireDate);
        version.setFileId(500L);
        QualificationSnapshot snapshot = new QualificationSnapshot("SCM-QL-202612-000001",
                "SUPPLIER", 10L, 1L, "营业执照", certificateNo, issuingAuthority,
                issueDate == null ? null : issueDate.toString(),
                effectiveDate == null ? null : effectiveDate.toString(),
                expireDate == null ? null : expireDate.toString(), 500L, scopes);
        var built = ScmSupplierQualificationSnapshots.build(snapshot);
        version.setQualificationSnapshot(built.json());
        version.setSnapshotSchemaVersion(1);
        version.setSnapshotDigest(built.digest());
        version.setReviewStatus(reviewStatus);
        version.setVersionStatus(versionStatus);
        version.setCreatedBy(99L);
        version.setCreatedAt(LocalDateTime.now());
        return version;
    }

    private ScmSupplierQualificationScope activeScope(Long qualificationId, String scopeType,
            Long materialCategoryId, Long materialId, String businessScopeCode, Long sourceSiteId,
            LocalDate expireDate)
    {
        ScmSupplierQualificationScope scope = new ScmSupplierQualificationScope();
        scope.setId(1L);
        scope.setQualificationId(qualificationId);
        scope.setScopeType(scopeType);
        scope.setMaterialCategoryId(materialCategoryId);
        scope.setMaterialId(materialId);
        scope.setBusinessScopeCode(businessScopeCode);
        scope.setSourceSiteId(sourceSiteId);
        scope.setScopeStatus("ACTIVE");
        scope.setEffectiveAt(LocalDateTime.now());
        scope.setExpireAt(expireDate.atTime(23, 59, 59));
        scope.setCreatedAt(LocalDateTime.now());
        return scope;
    }

    private ScmSupplierQualificationReview review(Long qualificationId, Long versionId, int round,
            Long reviewerId, String result, String comment, String rejectedReason)
    {
        ScmSupplierQualificationReview review = new ScmSupplierQualificationReview();
        review.setId(1L);
        review.setQualificationId(qualificationId);
        review.setQualificationVersionId(versionId);
        review.setReviewRound(round);
        review.setReviewerId(reviewerId);
        review.setReviewResult(result);
        review.setReviewComment(comment);
        review.setRejectedReason(rejectedReason);
        review.setReviewedAt(LocalDateTime.now());
        review.setCreatedAt(LocalDateTime.now());
        return review;
    }
}
