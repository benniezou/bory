package com.bory.scm.supplier.supply.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import org.springframework.dao.DuplicateKeyException;
import com.bory.scm.supplier.master.domain.ScmSupplier;
import com.bory.scm.supplier.master.mapper.ScmSupplierMapper;
import com.bory.scm.supplier.master.support.ScmNumberService;
import com.bory.scm.supplier.source.domain.ScmSupplierSource;
import com.bory.scm.supplier.source.domain.ScmSupplierSourceRelation;
import com.bory.scm.supplier.source.domain.ScmSupplierSourceSite;
import com.bory.scm.supplier.source.mapper.ScmSupplierSourceMapper;
import com.bory.scm.supplier.source.mapper.ScmSupplierSourceRelationMapper;
import com.bory.scm.supplier.source.mapper.ScmSupplierSourceSiteMapper;
import com.bory.scm.supplier.site.domain.ScmSupplierSite;
import com.bory.scm.supplier.site.mapper.ScmSupplierSiteMapper;
import com.bory.scm.supplier.site.mapper.ScmSupplierSiteUsageMapper;
import com.bory.scm.supplier.supply.domain.ScmSupplierMaterial;
import com.bory.scm.supplier.supply.domain.ScmSupplierSupplyQualification;
import com.bory.scm.supplier.supply.domain.ScmSupplierSupplyQualificationApply;
import com.bory.scm.supplier.supply.domain.ScmSupplierSupplyQualificationReceive;
import com.bory.scm.supplier.supply.domain.ScmSupplierSupplyQualificationReview;
import com.bory.scm.supplier.supply.domain.ScmSupplierSupplyQualificationVersion;
import com.bory.scm.supplier.supply.domain.ScmSupplierSupplyScopeLock;
import com.bory.scm.supplier.supply.domain.ScmSupplierSupplyShipping;
import com.bory.scm.supplier.supply.dto.ScmSupplierSupplyDtos.ApplySaveRequest;
import com.bory.scm.supplier.supply.dto.ScmSupplierSupplyDtos.ReviewRequest;
import com.bory.scm.supplier.supply.dto.ScmSupplierSupplyDtos.ShippingSiteInput;
import com.bory.scm.supplier.supply.mapper.ScmReferenceQueryMapper;
import com.bory.scm.supplier.supply.mapper.ScmSupplierMaterialMapper;
import com.bory.scm.supplier.supply.mapper.ScmSupplierSupplyQualificationApplyMapper;
import com.bory.scm.supplier.supply.mapper.ScmSupplierSupplyQualificationMapper;
import com.bory.scm.supplier.supply.mapper.ScmSupplierSupplyQualificationReceiveMapper;
import com.bory.scm.supplier.supply.mapper.ScmSupplierSupplyQualificationReviewMapper;
import com.bory.scm.supplier.supply.mapper.ScmSupplierSupplyQualificationVersionMapper;
import com.bory.scm.supplier.supply.mapper.ScmSupplierSupplyScopeLockMapper;
import com.bory.scm.supplier.supply.mapper.ScmSupplierSupplyShippingMapper;
import com.bory.scm.supplier.supply.support.ScmSupplierSupplySnapshots;
import com.bory.scm.supplier.supply.support.ScmSupplierSupplySnapshots.ShippingSiteSnapshot;
import com.bory.scm.supplier.supply.support.ScmSupplierSupplySnapshots.SupplySnapshot;
import com.bory.scm.supplier.supply.vo.ScmSupplierSupplyVOs.ApplyDetailVO;
import com.bory.scm.supplier.supply.vo.ScmSupplierSupplyVOs.QualificationDetailVO;

class ScmSupplierSupplyServiceImplTest
{
    private ScmSupplierSupplyQualificationMapper qualificationMapper;
    private ScmSupplierSupplyQualificationVersionMapper versionMapper;
    private ScmSupplierSupplyQualificationReceiveMapper receiveMapper;
    private ScmSupplierSupplyShippingMapper shippingMapper;
    private ScmSupplierSupplyQualificationApplyMapper applyMapper;
    private ScmSupplierSupplyQualificationReviewMapper reviewMapper;
    private ScmSupplierSupplyScopeLockMapper scopeLockMapper;
    private ScmSupplierMaterialMapper materialMapper;
    private ScmSupplierMapper supplierMapper;
    private ScmSupplierSourceMapper sourceMapper;
    private ScmSupplierSourceRelationMapper sourceRelMapper;
    private ScmSupplierSourceSiteMapper sourceSiteMapper;
    private ScmSupplierSiteMapper supplierSiteMapper;
    private ScmSupplierSiteUsageMapper siteUsageMapper;
    private ScmReferenceQueryMapper referenceQueryMapper;
    private ScmNumberService numberService;
    private ScmSupplierSupplyServiceImpl service;

    @BeforeEach
    void setUp()
    {
        initTableInfo(ScmSupplierMaterial.class);
        initTableInfo(ScmSupplierSupplyQualification.class);
        initTableInfo(ScmSupplierSupplyQualificationReceive.class);
        initTableInfo(ScmSupplierSupplyShipping.class);
        initTableInfo(ScmSupplierSupplyQualificationVersion.class);
        initTableInfo(ScmSupplierSupplyQualificationApply.class);
        initTableInfo(ScmSupplierSupplyQualificationReview.class);
        initTableInfo(ScmSupplierSupplyScopeLock.class);

        qualificationMapper = mock(ScmSupplierSupplyQualificationMapper.class);
        versionMapper = mock(ScmSupplierSupplyQualificationVersionMapper.class);
        receiveMapper = mock(ScmSupplierSupplyQualificationReceiveMapper.class);
        shippingMapper = mock(ScmSupplierSupplyShippingMapper.class);
        applyMapper = mock(ScmSupplierSupplyQualificationApplyMapper.class);
        reviewMapper = mock(ScmSupplierSupplyQualificationReviewMapper.class);
        scopeLockMapper = mock(ScmSupplierSupplyScopeLockMapper.class);
        materialMapper = mock(ScmSupplierMaterialMapper.class);
        supplierMapper = mock(ScmSupplierMapper.class);
        sourceMapper = mock(ScmSupplierSourceMapper.class);
        sourceRelMapper = mock(ScmSupplierSourceRelationMapper.class);
        sourceSiteMapper = mock(ScmSupplierSourceSiteMapper.class);
        supplierSiteMapper = mock(ScmSupplierSiteMapper.class);
        siteUsageMapper = mock(ScmSupplierSiteUsageMapper.class);
        referenceQueryMapper = mock(ScmReferenceQueryMapper.class);
        numberService = mock(ScmNumberService.class);

        when(qualificationMapper.insert(any(ScmSupplierSupplyQualification.class))).thenReturn(1);
        when(qualificationMapper.updateById(any(ScmSupplierSupplyQualification.class))).thenReturn(1);
        when(versionMapper.insert(any(ScmSupplierSupplyQualificationVersion.class))).thenReturn(1);
        when(versionMapper.updateById(any(ScmSupplierSupplyQualificationVersion.class))).thenReturn(1);
        when(receiveMapper.insert(any(ScmSupplierSupplyQualificationReceive.class))).thenReturn(1);
        when(receiveMapper.updateById(any(ScmSupplierSupplyQualificationReceive.class))).thenReturn(1);
        when(shippingMapper.insert(any(ScmSupplierSupplyShipping.class))).thenReturn(1);
        when(shippingMapper.updateById(any(ScmSupplierSupplyShipping.class))).thenReturn(1);
        when(applyMapper.insert(any(ScmSupplierSupplyQualificationApply.class))).thenReturn(1);
        when(applyMapper.updateById(any(ScmSupplierSupplyQualificationApply.class))).thenReturn(1);
        when(reviewMapper.insert(any(ScmSupplierSupplyQualificationReview.class))).thenReturn(1);
        when(scopeLockMapper.insertIgnore(any(ScmSupplierSupplyScopeLock.class))).thenReturn(1);
        when(scopeLockMapper.updateById(any(ScmSupplierSupplyScopeLock.class))).thenReturn(1);
        when(numberService.next(eq("SCM_SUPPLIER_SUPPLY_QUALIFICATION"), anyLong()))
                .thenReturn("SCM-SQ-202612-000001");
        when(numberService.next(eq("SCM_SUPPLIER_SUPPLY_APPLY"), anyLong()))
                .thenReturn("SCM-SA-202612-000001");
        when(numberService.next(eq("SCM_SUPPLIER_MATERIAL"), anyLong()))
                .thenReturn("SCM-SM-202612-000001");

        service = new ScmSupplierSupplyServiceImpl(qualificationMapper, versionMapper, receiveMapper,
                shippingMapper, applyMapper, reviewMapper, scopeLockMapper, materialMapper, supplierMapper,
                sourceMapper, sourceRelMapper, sourceSiteMapper, supplierSiteMapper, siteUsageMapper,
                referenceQueryMapper, numberService);
    }

    private static void initTableInfo(Class<?> type)
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, type);
    }

    @Test
    void createNewApplyCreatesDraftQualificationFirstVersionAndApplication()
    {
        when(materialMapper.selectById(20L)).thenReturn(material(20L, 10L, 100L, "ACTIVE"));
        when(sourceRelMapper.selectById(40L)).thenReturn(relation(40L, 10L, 30L, "ACTIVE", 1, 2));
        when(qualificationMapper.countOpenByBusinessScope(20L, 30L, 50L)).thenReturn(0);

        LocalDateTime expireAt = LocalDateTime.of(2027, 12, 31, 23, 59, 59);
        ApplySaveRequest request = new ApplySaveRequest(null, 10L, 20L, 100L, 30L, 40L, 50L, " new ",
                " 首次申请 ", " specified ", List.of(202L, 201L),
                List.of(new ShippingSiteInput(60L, 1)), expireAt);

        ApplyDetailVO result = service.createApply(request, 99L);

        ArgumentCaptor<ScmSupplierSupplyQualification> qCap = ArgumentCaptor.forClass(
                ScmSupplierSupplyQualification.class);
        verify(qualificationMapper).insert(qCap.capture());
        ScmSupplierSupplyQualification qualification = qCap.getValue();
        assertNotNull(qualification.getId());
        assertEquals("SCM-SQ-202612-000001", qualification.getQualificationCode());
        assertEquals(10L, qualification.getSupplierId());
        assertEquals(20L, qualification.getSupplierMaterialId());
        assertEquals(100L, qualification.getMaterialId());
        assertEquals(30L, qualification.getSourceId());
        assertEquals(40L, qualification.getSourceRelId());
        assertEquals(2, qualification.getSourceRelVersionNo());
        assertEquals(50L, qualification.getSourceSiteId());
        assertEquals("SPECIFIED", qualification.getReceiveScopeType());
        assertEquals("DRAFT", qualification.getQualificationStatus());
        assertNull(qualification.getCurrentVersionId());
        assertEquals(1, qualification.getVersion());
        assertNull(qualification.getApprovedAt());
        assertNull(qualification.getExpireAt());
        assertNotNull(qualification.getCreatedAt());
        assertNotNull(qualification.getUpdatedAt());
        verify(numberService).next("SCM_SUPPLIER_SUPPLY_QUALIFICATION", qualification.getId());

        ArgumentCaptor<ScmSupplierSupplyQualificationVersion> vCap = ArgumentCaptor.forClass(
                ScmSupplierSupplyQualificationVersion.class);
        verify(versionMapper).insert(vCap.capture());
        ScmSupplierSupplyQualificationVersion version = vCap.getValue();
        assertNotNull(version.getId());
        assertEquals(qualification.getId(), version.getSupplyQualificationId());
        assertEquals(1, version.getVersionNo());
        assertEquals(10L, version.getSupplierId());
        assertEquals(100L, version.getMaterialId());
        assertEquals(30L, version.getSourceId());
        assertEquals(40L, version.getSourceRelId());
        assertEquals(2, version.getSourceRelVersionNo());
        assertEquals(50L, version.getSourceSiteId());
        assertEquals("SPECIFIED", version.getReceiveScopeType());
        assertEquals(1, version.getSnapshotSchemaVersion());
        assertEquals(64, version.getSnapshotDigest().length());
        assertEquals("DRAFT", version.getReviewStatus());
        assertEquals("PENDING", version.getVersionStatus());
        assertNull(version.getEffectiveAt());
        assertEquals(expireAt, version.getExpireAt());
        assertNotNull(version.getCreatedAt());
        SupplySnapshot snapshot = ScmSupplierSupplySnapshots.parse(version.getQualificationSnapshot());
        assertEquals("SCM-SQ-202612-000001", snapshot.qualificationCode());
        assertEquals(List.of(201L, 202L), snapshot.receiveLocationIds());
        assertEquals(1, snapshot.shippingSites().size());
        assertEquals(60L, snapshot.shippingSites().get(0).supplierSiteId());
        assertEquals(1, snapshot.shippingSites().get(0).isPrimary());

        ArgumentCaptor<ScmSupplierSupplyQualificationApply> aCap = ArgumentCaptor.forClass(
                ScmSupplierSupplyQualificationApply.class);
        verify(applyMapper).insert(aCap.capture());
        ScmSupplierSupplyQualificationApply apply = aCap.getValue();
        assertNotNull(apply.getId());
        assertEquals("SCM-SA-202612-000001", apply.getApplyCode());
        assertEquals(qualification.getId(), apply.getSupplyQualificationId());
        assertEquals(10L, apply.getSupplierId());
        assertEquals(20L, apply.getSupplierMaterialId());
        assertEquals(100L, apply.getMaterialId());
        assertEquals(30L, apply.getSourceId());
        assertEquals(40L, apply.getSourceRelId());
        assertEquals(50L, apply.getSourceSiteId());
        assertEquals("NEW", apply.getApplyType());
        assertEquals(version.getId(), apply.getProposedVersionId());
        assertEquals("DRAFT", apply.getApplyStatus());
        assertEquals(99L, apply.getApplicantId());
        assertEquals("首次申请", apply.getApplyReason());
        assertNull(apply.getSubmittedAt());
        assertNotNull(apply.getCreatedAt());
        verify(numberService).next("SCM_SUPPLIER_SUPPLY_APPLY", apply.getId());

        assertEquals("SCM-SA-202612-000001", result.apply().applyCode());
        assertEquals("DRAFT", result.apply().applyStatus());
        assertEquals(version.getId(), result.proposedVersion().id());
        assertEquals(List.of(201L, 202L), result.proposedVersion().receiveLocationIds());
        assertTrue(result.reviews().isEmpty());
    }

    @Test
    void createNewApplyValidatesScopeRulesAndOpenQualification()
    {
        when(materialMapper.selectById(20L)).thenReturn(material(20L, 10L, 100L, "SUSPENDED"));
        when(sourceRelMapper.selectById(40L)).thenReturn(relation(40L, 10L, 30L, "ACTIVE", 1, 2));
        ApplySaveRequest base = new ApplySaveRequest(null, 10L, 20L, 100L, 30L, 40L, 50L, "NEW", "首次申请",
                "SPECIFIED", List.of(201L), List.of(), null);
        ServiceException suspended = assertThrows(ServiceException.class,
                () -> service.createApply(base, 99L));
        assertEquals("供应商物料合作关系未生效", suspended.getMessage());

        when(materialMapper.selectById(20L)).thenReturn(material(20L, 10L, 100L, "ACTIVE"));
        when(qualificationMapper.countOpenByBusinessScope(20L, 30L, 50L)).thenReturn(1);
        ServiceException duplicate = assertThrows(ServiceException.class,
                () -> service.createApply(base, 99L));
        assertEquals(HttpStatus.CONFLICT, duplicate.getCode());
        assertEquals("该供应商物料及生产来源地点已存在供货资格", duplicate.getMessage());
        when(qualificationMapper.countOpenByBusinessScope(20L, 30L, 50L)).thenReturn(0);

        ApplySaveRequest allWithLocation = new ApplySaveRequest(null, 10L, 20L, 100L, 30L, 40L, 50L,
                "NEW", "首次申请", "ALL", List.of(201L), List.of(), null);
        ServiceException allError = assertThrows(ServiceException.class,
                () -> service.createApply(allWithLocation, 99L));
        assertEquals("ALL 接收范围不能指定接收地点", allError.getMessage());

        ApplySaveRequest specifiedEmpty = new ApplySaveRequest(null, 10L, 20L, 100L, 30L, 40L, 50L,
                "NEW", "首次申请", "SPECIFIED", List.of(), List.of(), null);
        ServiceException emptyError = assertThrows(ServiceException.class,
                () -> service.createApply(specifiedEmpty, 99L));
        assertEquals("指定接收范围至少需要一个有效接收地点", emptyError.getMessage());

        ApplySaveRequest duplicateShipping = new ApplySaveRequest(null, 10L, 20L, 100L, 30L, 40L, 50L,
                "NEW", "首次申请", "SPECIFIED", List.of(201L),
                List.of(new ShippingSiteInput(60L, 0), new ShippingSiteInput(60L, 1)), null);
        ServiceException shippingError = assertThrows(ServiceException.class,
                () -> service.createApply(duplicateShipping, 99L));
        assertEquals("发货地点不能重复", shippingError.getMessage());

        ApplySaveRequest multiplePrimary = new ApplySaveRequest(null, 10L, 20L, 100L, 30L, 40L, 50L,
                "NEW", "首次申请", "SPECIFIED", List.of(201L),
                List.of(new ShippingSiteInput(60L, 1), new ShippingSiteInput(61L, 1)), null);
        ServiceException primaryError = assertThrows(ServiceException.class,
                () -> service.createApply(multiplePrimary, 99L));
        assertEquals("最多只能有一个主要发货地点", primaryError.getMessage());

        ApplySaveRequest expired = new ApplySaveRequest(null, 10L, 20L, 100L, 30L, 40L, 50L,
                "NEW", "首次申请", "SPECIFIED", List.of(201L), List.of(),
                LocalDateTime.now().minusMinutes(1));
        ServiceException expiredError = assertThrows(ServiceException.class,
                () -> service.createApply(expired, 99L));
        assertEquals("资格失效时间必须晚于当前时间", expiredError.getMessage());
    }

    @Test
    void createChangeApplyCreatesNextVersionAndRejectsInFlightVersion()
    {
        ScmSupplierSupplyQualification existing = qualification(70L, "APPROVED", 71L, 1);
        existing.setExpireAt(LocalDateTime.of(2027, 6, 30, 23, 59, 59));
        when(qualificationMapper.selectByIdForUpdate(70L)).thenReturn(existing);
        when(materialMapper.selectById(20L)).thenReturn(material(20L, 10L, 100L, "ACTIVE"));
        when(sourceRelMapper.selectById(40L)).thenReturn(relation(40L, 10L, 30L, "ACTIVE", 1, 2));
        when(versionMapper.countInFlightByQualificationId(70L, null)).thenReturn(0);
        when(versionMapper.selectMaxVersionNo(70L)).thenReturn(1);

        LocalDateTime expireAt = LocalDateTime.of(2028, 1, 1, 0, 0, 0);
        ApplySaveRequest request = new ApplySaveRequest(70L, 10L, 20L, 100L, 30L, 40L, 50L, "CHANGE",
                "扩大接收范围", "ALL", List.of(), List.of(new ShippingSiteInput(60L, 0)), expireAt);
        ApplyDetailVO result = service.createApply(request, 99L);

        ArgumentCaptor<ScmSupplierSupplyQualificationVersion> vCap = ArgumentCaptor.forClass(
                ScmSupplierSupplyQualificationVersion.class);
        verify(versionMapper).insert(vCap.capture());
        ScmSupplierSupplyQualificationVersion version = vCap.getValue();
        assertEquals(70L, version.getSupplyQualificationId());
        assertEquals(2, version.getVersionNo());
        assertEquals("ALL", version.getReceiveScopeType());
        assertEquals("DRAFT", version.getReviewStatus());
        assertEquals("PENDING", version.getVersionStatus());
        assertEquals(expireAt, version.getExpireAt());
        assertEquals(71L, existing.getCurrentVersionId());
        assertEquals("APPROVED", existing.getQualificationStatus());
        assertEquals("CHANGE", result.apply().applyType());
        assertEquals(version.getId(), result.apply().proposedVersionId());

        when(versionMapper.countInFlightByQualificationId(70L, null)).thenReturn(1);
        ServiceException inFlight = assertThrows(ServiceException.class,
                () -> service.createApply(request, 99L));
        assertEquals(HttpStatus.CONFLICT, inFlight.getCode());
        assertEquals("该供货资格存在处理中的版本，不能重复申请", inFlight.getMessage());
    }

    @Test
    void createRenewAndRestoreApplyEnforcesStatusAndExpiry()
    {
        ScmSupplierSupplyQualification existing = qualification(70L, "APPROVED", 71L, 1);
        LocalDateTime currentExpire = LocalDateTime.of(2027, 6, 30, 23, 59, 59);
        existing.setExpireAt(currentExpire);
        when(qualificationMapper.selectByIdForUpdate(70L)).thenReturn(existing);
        when(materialMapper.selectById(20L)).thenReturn(material(20L, 10L, 100L, "ACTIVE"));
        when(sourceRelMapper.selectById(40L)).thenReturn(relation(40L, 10L, 30L, "ACTIVE", 1, 2));
        when(versionMapper.countInFlightByQualificationId(70L, null)).thenReturn(0);
        when(versionMapper.selectMaxVersionNo(70L)).thenReturn(1);

        ApplySaveRequest renewNoExpire = new ApplySaveRequest(70L, 10L, 20L, 100L, 30L, 40L, 50L,
                "RENEW", "续期", "ALL", List.of(), List.of(), null);
        ServiceException noExpire = assertThrows(ServiceException.class,
                () -> service.createApply(renewNoExpire, 99L));
        assertEquals("续期申请必须填写新的失效时间", noExpire.getMessage());

        ApplySaveRequest renewNotAfter = new ApplySaveRequest(70L, 10L, 20L, 100L, 30L, 40L, 50L,
                "RENEW", "续期", "ALL", List.of(), List.of(), currentExpire.minusDays(1));
        ServiceException notAfter = assertThrows(ServiceException.class,
                () -> service.createApply(renewNotAfter, 99L));
        assertEquals("续期失效时间必须晚于当前资格失效时间", notAfter.getMessage());

        ApplySaveRequest validRenew = new ApplySaveRequest(70L, 10L, 20L, 100L, 30L, 40L, 50L,
                "RENEW", "续期", "ALL", List.of(), List.of(), currentExpire.plusYears(1));
        ApplyDetailVO renewResult = service.createApply(validRenew, 99L);
        assertEquals("RENEW", renewResult.apply().applyType());

        ApplySaveRequest restoreOnApproved = new ApplySaveRequest(70L, 10L, 20L, 100L, 30L, 40L, 50L,
                "RESTORE", "恢复", "ALL", List.of(), List.of(), currentExpire.plusYears(1));
        ServiceException badRestore = assertThrows(ServiceException.class,
                () -> service.createApply(restoreOnApproved, 99L));
        assertEquals("仅暂停或已过期状态的供货资格允许恢复申请", badRestore.getMessage());

        existing.setQualificationStatus("SUSPENDED");
        ApplyDetailVO restoreResult = service.createApply(restoreOnApproved, 99L);
        assertEquals("RESTORE", restoreResult.apply().applyType());
    }

    @Test
    void createNewApplyMapsActiveBusinessScopeDuplicateKeyToConflict()
    {
        when(materialMapper.selectById(20L)).thenReturn(material(20L, 10L, 100L, "ACTIVE"));
        when(sourceRelMapper.selectById(40L)).thenReturn(relation(40L, 10L, 30L, "ACTIVE", 1, 2));
        when(qualificationMapper.countOpenByBusinessScope(20L, 30L, 50L)).thenReturn(0);
        when(applyMapper.insert(any(ScmSupplierSupplyQualificationApply.class)))
                .thenThrow(new DuplicateKeyException(
                        "Duplicate entry '20|30|50' for key "
                                + "'scm_supplier_supply_qualification_apply.uk_supply_apply_new_scope'"));
        ApplySaveRequest request = new ApplySaveRequest(null, 10L, 20L, 100L, 30L, 40L, 50L, "NEW",
                "首次申请", "SPECIFIED", List.of(202L, 201L),
                List.of(new ShippingSiteInput(60L, 1)), LocalDateTime.of(2027, 12, 31, 23, 59, 59));

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.createApply(request, 99L));
        assertEquals(HttpStatus.CONFLICT, e.getCode());
        assertEquals("该供应商物料及生产来源地点已存在供货资格", e.getMessage());
    }

    @Test
    void createNewApplyKeepsApplyCodeConflictMessageForOtherDuplicateKeys()
    {
        when(materialMapper.selectById(20L)).thenReturn(material(20L, 10L, 100L, "ACTIVE"));
        when(sourceRelMapper.selectById(40L)).thenReturn(relation(40L, 10L, 30L, "ACTIVE", 1, 2));
        when(qualificationMapper.countOpenByBusinessScope(20L, 30L, 50L)).thenReturn(0);
        when(applyMapper.insert(any(ScmSupplierSupplyQualificationApply.class)))
                .thenThrow(new DuplicateKeyException(
                        "Duplicate entry 'SCM-SA-202612-000001' for key "
                                + "'scm_supplier_supply_qualification_apply.uk_supply_apply_code'"));
        ApplySaveRequest request = new ApplySaveRequest(null, 10L, 20L, 100L, 30L, 40L, 50L, "NEW",
                "首次申请", "SPECIFIED", List.of(202L, 201L),
                List.of(new ShippingSiteInput(60L, 1)), LocalDateTime.of(2027, 12, 31, 23, 59, 59));

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.createApply(request, 99L));
        assertEquals(HttpStatus.CONFLICT, e.getCode());
        assertEquals("供货资格申请编码已存在，请重试", e.getMessage());
    }

    @Test
    void updateApplyMapsActiveBusinessScopeDuplicateKeyToConflict()
    {
        ScmSupplierSupplyQualification qualification = qualification(70L, "DRAFT", null, 1);
        ScmSupplierSupplyQualificationApply apply = apply(80L, 70L, 72L, "NEW", "DRAFT");
        ScmSupplierSupplyQualificationVersion version = version(72L, 70L, 1, "SPECIFIED",
                List.of(201L), List.of(new ShippingSiteSnapshot(60L, 0)), "DRAFT", "PENDING",
                LocalDateTime.of(2027, 12, 31, 23, 59, 59));
        when(applyMapper.selectByIdForUpdate(80L)).thenReturn(apply);
        when(qualificationMapper.selectByIdForUpdate(70L)).thenReturn(qualification);
        when(versionMapper.selectByIdForUpdate(72L)).thenReturn(version);
        when(materialMapper.selectById(20L)).thenReturn(material(20L, 10L, 100L, "ACTIVE"));
        when(sourceRelMapper.selectById(40L)).thenReturn(relation(40L, 10L, 30L, "ACTIVE", 1, 2));
        when(applyMapper.updateById(any(ScmSupplierSupplyQualificationApply.class)))
                .thenThrow(new DuplicateKeyException(
                        "Duplicate entry '20|30|50' for key "
                                + "'scm_supplier_supply_qualification_apply.uk_supply_apply_new_scope'"));
        ApplySaveRequest request = new ApplySaveRequest(70L, 10L, 20L, 100L, 30L, 40L, 50L, "NEW",
                "变更来源地点", "SPECIFIED", List.of(203L, 202L),
                List.of(new ShippingSiteInput(61L, 1)), LocalDateTime.of(2028, 3, 31, 23, 59, 59));

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.updateApply(80L, request, 99L));
        assertEquals(HttpStatus.CONFLICT, e.getCode());
        assertEquals("该供应商物料及生产来源地点已存在供货资格", e.getMessage());
    }

    @Test
    void updateApplyRewritesSnapshotAndRejectsNonEditableApplication()
    {
        ScmSupplierSupplyQualification qualification = qualification(70L, "DRAFT", null, 1);
        ScmSupplierSupplyQualificationApply apply = apply(80L, 70L, 72L, "NEW", "DRAFT");
        ScmSupplierSupplyQualificationVersion version = version(72L, 70L, 1, "SPECIFIED",
                List.of(201L), List.of(new ShippingSiteSnapshot(60L, 0)), "DRAFT", "PENDING",
                LocalDateTime.of(2027, 12, 31, 23, 59, 59));
        when(applyMapper.selectByIdForUpdate(80L)).thenReturn(apply);
        when(qualificationMapper.selectByIdForUpdate(70L)).thenReturn(qualification);
        when(versionMapper.selectByIdForUpdate(72L)).thenReturn(version);
        when(materialMapper.selectById(20L)).thenReturn(material(20L, 10L, 100L, "ACTIVE"));
        when(sourceRelMapper.selectById(40L)).thenReturn(relation(40L, 10L, 30L, "ACTIVE", 1, 2));

        LocalDateTime newExpire = LocalDateTime.of(2028, 3, 31, 23, 59, 59);
        ApplySaveRequest request = new ApplySaveRequest(70L, 10L, 20L, 100L, 30L, 40L, 50L, "NEW",
                "补充接收地点", "SPECIFIED", List.of(203L, 202L),
                List.of(new ShippingSiteInput(61L, 1)), newExpire);
        ApplyDetailVO result = service.updateApply(80L, request, 99L);

        ArgumentCaptor<ScmSupplierSupplyQualificationVersion> vCap = ArgumentCaptor.forClass(
                ScmSupplierSupplyQualificationVersion.class);
        verify(versionMapper).updateById(vCap.capture());
        ScmSupplierSupplyQualificationVersion updatedVersion = vCap.getValue();
        SupplySnapshot snapshot = ScmSupplierSupplySnapshots.parse(updatedVersion.getQualificationSnapshot());
        assertEquals(List.of(202L, 203L), snapshot.receiveLocationIds());
        assertEquals(61L, snapshot.shippingSites().get(0).supplierSiteId());
        assertEquals(newExpire, updatedVersion.getExpireAt());
        assertEquals("DRAFT", updatedVersion.getReviewStatus());
        assertEquals("PENDING", updatedVersion.getVersionStatus());

        ArgumentCaptor<ScmSupplierSupplyQualificationApply> aCap = ArgumentCaptor.forClass(
                ScmSupplierSupplyQualificationApply.class);
        verify(applyMapper).updateById(aCap.capture());
        assertEquals("补充接收地点", aCap.getValue().getApplyReason());
        assertEquals(72L, aCap.getValue().getProposedVersionId());
        assertEquals(List.of(202L, 203L), result.proposedVersion().receiveLocationIds());

        apply.setApplyStatus("APPROVED");
        ServiceException notEditable = assertThrows(ServiceException.class,
                () -> service.updateApply(80L, request, 99L));
        assertEquals("当前状态不允许修改供货资格申请", notEditable.getMessage());
    }

    @Test
    void submitApplyValidatesPrerequisitesAndMarksSubmitted()
    {
        ScmSupplierSupplyQualificationApply apply = apply(80L, 70L, 72L, "NEW", "DRAFT");
        ScmSupplierSupplyQualification qualification = qualification(70L, "DRAFT", null, 1);
        ScmSupplierSupplyQualificationVersion version = version(72L, 70L, 1, "SPECIFIED",
                List.of(201L, 202L), List.of(new ShippingSiteSnapshot(60L, 1)), "DRAFT", "PENDING",
                LocalDateTime.of(2027, 12, 31, 23, 59, 59));
        when(applyMapper.selectByIdForUpdate(80L)).thenReturn(apply);
        when(qualificationMapper.selectByIdForUpdate(70L)).thenReturn(qualification);
        when(versionMapper.selectByIdForUpdate(72L)).thenReturn(version);
        stubValidPrerequisites();

        ApplyDetailVO result = service.submitApply(80L, 99L);

        ArgumentCaptor<ScmSupplierSupplyQualificationVersion> vCap = ArgumentCaptor.forClass(
                ScmSupplierSupplyQualificationVersion.class);
        verify(versionMapper).updateById(vCap.capture());
        assertEquals("SUBMITTED", vCap.getValue().getReviewStatus());
        ArgumentCaptor<ScmSupplierSupplyQualificationApply> aCap = ArgumentCaptor.forClass(
                ScmSupplierSupplyQualificationApply.class);
        verify(applyMapper).updateById(aCap.capture());
        assertEquals("SUBMITTED", aCap.getValue().getApplyStatus());
        assertNotNull(aCap.getValue().getSubmittedAt());
        ArgumentCaptor<ScmSupplierSupplyQualification> qCap = ArgumentCaptor.forClass(
                ScmSupplierSupplyQualification.class);
        verify(qualificationMapper).updateById(qCap.capture());
        assertEquals("PENDING_REVIEW", qCap.getValue().getQualificationStatus());
        assertNotNull(qCap.getValue().getUpdatedAt());
        assertEquals("SUBMITTED", result.apply().applyStatus());
    }

    @Test
    void submitApplyRejectsFailedPrerequisites()
    {
        ScmSupplierSupplyQualificationApply apply = apply(80L, 70L, 72L, "NEW", "DRAFT");
        ScmSupplierSupplyQualification qualification = qualification(70L, "DRAFT", null, 1);
        ScmSupplierSupplyQualificationVersion version = version(72L, 70L, 1, "SPECIFIED",
                List.of(201L, 202L), List.of(new ShippingSiteSnapshot(60L, 1)), "DRAFT", "PENDING",
                LocalDateTime.of(2027, 12, 31, 23, 59, 59));
        when(applyMapper.selectByIdForUpdate(80L)).thenReturn(apply);
        when(qualificationMapper.selectByIdForUpdate(70L)).thenReturn(qualification);
        when(versionMapper.selectByIdForUpdate(72L)).thenReturn(version);
        stubValidPrerequisites();

        when(supplierMapper.selectById(10L)).thenReturn(supplier(10L, "APPROVED", "SUSPENDED"));
        assertServiceError("供应商合作状态不允许开展业务", () -> service.submitApply(80L, 99L));
        stubValidPrerequisites();

        when(materialMapper.selectById(20L)).thenReturn(material(20L, 10L, 100L, "SUSPENDED"));
        assertServiceError("供应商物料合作关系未生效", () -> service.submitApply(80L, 99L));
        when(materialMapper.selectById(20L)).thenReturn(material(20L, 10L, 100L, "ACTIVE"));

        when(referenceQueryMapper.countUsableMaterial(100L)).thenReturn(0);
        assertServiceError("物料不存在或已停用", () -> service.submitApply(80L, 99L));
        when(referenceQueryMapper.countUsableMaterial(100L)).thenReturn(1);

        when(sourceMapper.selectById(30L)).thenReturn(source(30L, "DRAFT", "ACTIVE"));
        assertServiceError("生产来源主体未验证通过", () -> service.submitApply(80L, 99L));
        when(sourceMapper.selectById(30L)).thenReturn(source(30L, "VERIFIED", "ACTIVE"));

        when(sourceRelMapper.selectById(40L)).thenReturn(relation(40L, 10L, 30L, "TERMINATED", 0, 2));
        assertServiceError("生产来源关系已失效", () -> service.submitApply(80L, 99L));
        when(sourceRelMapper.selectById(40L)).thenReturn(relation(40L, 10L, 30L, "ACTIVE", 1, 3));
        assertServiceError("生产来源关系版本已变化，请更新申请", () -> service.submitApply(80L, 99L));
        when(sourceRelMapper.selectById(40L)).thenReturn(relation(40L, 10L, 30L, "ACTIVE", 1, 2));

        when(sourceSiteMapper.selectById(50L)).thenReturn(sourceSite(50L, 30L, "INACTIVE", "VERIFIED"));
        assertServiceError("生产地点未启用或验证未通过", () -> service.submitApply(80L, 99L));
        when(sourceSiteMapper.selectById(50L)).thenReturn(sourceSite(50L, 30L, "ACTIVE", "VERIFIED"));

        when(referenceQueryMapper.countUsableReceiveLocation(201L)).thenReturn(0);
        assertServiceError("接收地点不存在或已停用：201", () -> service.submitApply(80L, 99L));
        when(referenceQueryMapper.countUsableReceiveLocation(201L)).thenReturn(1);

        when(supplierSiteMapper.selectById(60L)).thenReturn(supplierSite(60L, 11L, "ACTIVE"));
        assertServiceError("发货地点不属于当前供应商", () -> service.submitApply(80L, 99L));
        when(supplierSiteMapper.selectById(60L)).thenReturn(supplierSite(60L, 10L, "ACTIVE"));

        when(siteUsageMapper.countCurrentShippingUsage(60L)).thenReturn(0);
        assertServiceError("发货地点未启用发货用途", () -> service.submitApply(80L, 99L));
        when(siteUsageMapper.countCurrentShippingUsage(60L)).thenReturn(1);

        version.setExpireAt(LocalDateTime.now().minusMinutes(1));
        assertServiceError("资格失效时间必须晚于当前时间", () -> service.submitApply(80L, 99L));
    }

    @Test
    void reviewApplyAppendsRoundsAndUpdatesStatuses()
    {
        ScmSupplierSupplyQualificationApply apply = apply(80L, 70L, 72L, "NEW", "SUBMITTED");
        ScmSupplierSupplyQualification qualification = qualification(70L, "PENDING_REVIEW", null, 1);
        ScmSupplierSupplyQualificationVersion version = version(72L, 70L, 1, "ALL", List.of(), List.of(),
                "SUBMITTED", "PENDING", LocalDateTime.of(2027, 12, 31, 23, 59, 59));
        when(applyMapper.selectByIdForUpdate(80L)).thenReturn(apply);
        when(qualificationMapper.selectByIdForUpdate(70L)).thenReturn(qualification);
        when(versionMapper.selectByIdForUpdate(72L)).thenReturn(version);
        when(reviewMapper.selectMaxRoundByApplyId(80L)).thenReturn(null);

        ApplyDetailVO returned = service.reviewApply(80L, new ReviewRequest("RETURNED", "请补充资料"), 88L);

        ArgumentCaptor<ScmSupplierSupplyQualificationReview> rCap = ArgumentCaptor.forClass(
                ScmSupplierSupplyQualificationReview.class);
        verify(reviewMapper).insert(rCap.capture());
        ScmSupplierSupplyQualificationReview firstReview = rCap.getValue();
        assertNotNull(firstReview.getId());
        assertEquals(80L, firstReview.getApplyId());
        assertEquals(72L, firstReview.getQualificationVersionId());
        assertEquals(1, firstReview.getReviewRound());
        assertEquals(88L, firstReview.getReviewerId());
        assertEquals("RETURNED", firstReview.getReviewResult());
        assertEquals("请补充资料", firstReview.getReviewComment());
        assertNotNull(firstReview.getReviewedAt());
        assertNotNull(firstReview.getCreatedAt());
        assertEquals("RETURNED", apply.getApplyStatus());
        assertEquals("RETURNED", version.getReviewStatus());
        assertEquals("RETURNED", returned.apply().applyStatus());
        assertEquals(1, returned.reviews().size());

        apply.setApplyStatus("SUBMITTED");
        version.setReviewStatus("SUBMITTED");
        when(reviewMapper.selectMaxRoundByApplyId(80L)).thenReturn(1);
        service.reviewApply(80L, new ReviewRequest("APPROVED", "通过"), 88L);
        ArgumentCaptor<ScmSupplierSupplyQualificationReview> rCap2 = ArgumentCaptor.forClass(
                ScmSupplierSupplyQualificationReview.class);
        verify(reviewMapper, org.mockito.Mockito.times(2)).insert(rCap2.capture());
        assertEquals(2, rCap2.getAllValues().get(1).getReviewRound());
        assertEquals("APPROVED", apply.getApplyStatus());
        assertEquals("APPROVED", version.getReviewStatus());
        assertEquals("PENDING", version.getVersionStatus());

        apply.setApplyStatus("SUBMITTED");
        version.setReviewStatus("SUBMITTED");
        ServiceException noReason = assertThrows(ServiceException.class,
                () -> service.reviewApply(80L, new ReviewRequest("REJECTED", " "), 88L));
        assertEquals("驳回时审核意见不能为空", noReason.getMessage());

        service.reviewApply(80L, new ReviewRequest("REJECTED", "资料不实"), 88L);
        assertEquals("REJECTED", apply.getApplyStatus());
        assertEquals("REJECTED", version.getReviewStatus());
        assertEquals("REVOKED", version.getVersionStatus());
        assertEquals("REJECTED", qualification.getQualificationStatus());
    }

    @Test
    void activateApplySwitchesCurrentVersionSyncsScopesAndUpdatesLock()
    {
        ScmSupplierSupplyQualification qualification = qualification(70L, "APPROVED", 71L, 1);
        LocalDateTime newExpire = LocalDateTime.of(2028, 12, 31, 23, 59, 59);
        ScmSupplierSupplyQualificationVersion oldVersion = version(71L, 70L, 1, "SPECIFIED",
                List.of(201L), List.of(new ShippingSiteSnapshot(60L, 1)), "APPROVED", "ACTIVE",
                LocalDateTime.of(2027, 12, 31, 23, 59, 59));
        oldVersion.setEffectiveAt(LocalDateTime.now().minusMonths(6));
        ScmSupplierSupplyQualificationVersion newVersion = version(72L, 70L, 2, "ALL", List.of(),
                List.of(new ShippingSiteSnapshot(61L, 1)), "APPROVED", "PENDING", newExpire);
        ScmSupplierSupplyQualificationApply apply = apply(80L, 70L, 72L, "CHANGE", "APPROVED");
        when(applyMapper.selectByIdForUpdate(80L)).thenReturn(apply);
        when(qualificationMapper.selectByIdForUpdate(70L)).thenReturn(qualification);
        when(versionMapper.selectByIdForUpdate(72L)).thenReturn(newVersion);
        when(versionMapper.selectByIdForUpdate(71L)).thenReturn(oldVersion);
        stubValidPrerequisites();

        ScmSupplierSupplyScopeLock lock = new ScmSupplierSupplyScopeLock();
        lock.setId(900L);
        lock.setSupplierId(10L);
        lock.setMaterialId(100L);
        lock.setSourceId(30L);
        lock.setSourceSiteId(50L);
        lock.setScopeKey("INIT");
        lock.setVersion(0);
        when(scopeLockMapper.selectByScopeForUpdate(10L, 100L, 30L, 50L)).thenReturn(lock);
        when(qualificationMapper.selectActiveByScope(10L, 100L, 30L, 50L, 70L))
                .thenReturn(List.of());

        ScmSupplierSupplyQualificationReceive existingReceive = receive(500L, 70L, 201L, 1);
        when(receiveMapper.selectByQualificationId(70L)).thenReturn(List.of(existingReceive));
        ScmSupplierSupplyShipping existingShipping = shipping(600L, 70L, 60L, "ACTIVE", 1);
        when(shippingMapper.selectByQualificationId(70L)).thenReturn(List.of(existingShipping));
        when(receiveMapper.selectCurrentByQualificationId(70L)).thenReturn(List.of());
        when(shippingMapper.selectActiveByQualificationId(70L))
                .thenReturn(List.of(shipping(602L, 70L, 61L, "ACTIVE", 1)));

        QualificationDetailVO result = service.activateApply(80L, 99L);

        InOrder lockOrder = inOrder(scopeLockMapper);
        lockOrder.verify(scopeLockMapper).insertIgnore(any(ScmSupplierSupplyScopeLock.class));
        lockOrder.verify(scopeLockMapper).selectByScopeForUpdate(10L, 100L, 30L, 50L);

        assertEquals("SUPERSEDED", oldVersion.getVersionStatus());
        assertEquals("ACTIVE", newVersion.getVersionStatus());
        assertNotNull(newVersion.getEffectiveAt());
        assertEquals(newExpire, newVersion.getExpireAt());

        ArgumentCaptor<ScmSupplierSupplyQualification> qCap = ArgumentCaptor.forClass(
                ScmSupplierSupplyQualification.class);
        verify(qualificationMapper).updateById(qCap.capture());
        ScmSupplierSupplyQualification updated = qCap.getValue();
        assertEquals(72L, updated.getCurrentVersionId());
        assertEquals("APPROVED", updated.getQualificationStatus());
        assertEquals("ALL", updated.getReceiveScopeType());
        assertEquals(newExpire, updated.getExpireAt());
        assertNotNull(updated.getApprovedAt());
        assertEquals(2, updated.getVersion());
        assertNotNull(updated.getUpdatedAt());

        ArgumentCaptor<ScmSupplierSupplyScopeLock> lockCap = ArgumentCaptor.forClass(
                ScmSupplierSupplyScopeLock.class);
        verify(scopeLockMapper).updateById(lockCap.capture());
        assertEquals(70L, lockCap.getValue().getActiveQualificationId());
        assertEquals("ALL", lockCap.getValue().getScopeKey());
        assertEquals(1, lockCap.getValue().getVersion());
        assertNotNull(lockCap.getValue().getUpdatedAt());

        ArgumentCaptor<ScmSupplierSupplyQualificationReceive> rCap = ArgumentCaptor.forClass(
                ScmSupplierSupplyQualificationReceive.class);
        verify(receiveMapper).updateById(rCap.capture());
        assertEquals(0, rCap.getValue().getIsCurrent());
        assertNotNull(rCap.getValue().getExpireAt());

        ArgumentCaptor<ScmSupplierSupplyShipping> sCap = ArgumentCaptor.forClass(
                ScmSupplierSupplyShipping.class);
        verify(shippingMapper).insert(sCap.capture());
        assertEquals(61L, sCap.getValue().getSupplierSiteId());
        assertEquals("ACTIVE", sCap.getValue().getShippingStatus());
        assertEquals(1, sCap.getValue().getIsPrimary());
        assertEquals(newExpire, sCap.getValue().getExpireAt());
        verify(shippingMapper).updateById(existingShipping);
        assertEquals("INACTIVE", existingShipping.getShippingStatus());
        assertNotNull(existingShipping.getExpireAt());

        ArgumentCaptor<ScmSupplierSupplyQualificationApply> aCap = ArgumentCaptor.forClass(
                ScmSupplierSupplyQualificationApply.class);
        verify(applyMapper).updateById(aCap.capture());
        assertEquals("APPLIED", aCap.getValue().getApplyStatus());

        assertEquals(72L, result.qualification().currentVersionId());
        assertEquals("ACTIVE", result.currentVersion().versionStatus());
        assertTrue(result.receives().isEmpty());
        assertEquals(1, result.shippings().size());
        assertEquals(61L, result.shippings().get(0).supplierSiteId());
    }

    @Test
    void activateApplyChecksScopeLockConflictsAndValidationGuards()
    {
        ScmSupplierSupplyQualification qualification = qualification(70L, "APPROVED", 71L, 1);
        LocalDateTime expireAt = LocalDateTime.of(2028, 12, 31, 23, 59, 59);
        ScmSupplierSupplyQualificationVersion version = version(72L, 70L, 2, "SPECIFIED",
                List.of(201L, 202L), List.of(), "APPROVED", "PENDING", expireAt);
        ScmSupplierSupplyQualificationApply apply = apply(80L, 70L, 72L, "CHANGE", "APPROVED");
        when(applyMapper.selectByIdForUpdate(80L)).thenReturn(apply);
        when(qualificationMapper.selectByIdForUpdate(70L)).thenReturn(qualification);
        when(versionMapper.selectByIdForUpdate(72L)).thenReturn(version);
        stubValidPrerequisites();
        ScmSupplierSupplyScopeLock lock = new ScmSupplierSupplyScopeLock();
        lock.setId(900L);
        lock.setScopeKey("INIT");
        lock.setVersion(0);
        when(scopeLockMapper.selectByScopeForUpdate(10L, 100L, 30L, 50L)).thenReturn(lock);

        ScmSupplierSupplyQualification other = qualification(75L, "APPROVED", 76L, 1);
        other.setReceiveScopeType("SPECIFIED");
        when(qualificationMapper.selectActiveByScope(10L, 100L, 30L, 50L, 70L)).thenReturn(List.of(other));
        ScmSupplierSupplyQualificationReceive overlap = receive(700L, 75L, 202L, 1);
        when(receiveMapper.selectCurrentByQualificationId(75L)).thenReturn(List.of(overlap));
        ServiceException specifiedConflict = assertThrows(ServiceException.class,
                () -> service.activateApply(80L, 99L));
        assertEquals(HttpStatus.CONFLICT, specifiedConflict.getCode());
        assertEquals("指定接收地点与现有有效资格冲突", specifiedConflict.getMessage());

        other.setReceiveScopeType("ALL");
        ServiceException allConflict = assertThrows(ServiceException.class,
                () -> service.activateApply(80L, 99L));
        assertEquals(HttpStatus.CONFLICT, allConflict.getCode());
        assertEquals("供货范围与其他有效资格冲突", allConflict.getMessage());

        when(qualificationMapper.selectActiveByScope(10L, 100L, 30L, 50L, 70L)).thenReturn(List.of());
        version.setReviewStatus("SUBMITTED");
        assertServiceError("仅审核通过的供货资格版本允许生效", () -> service.activateApply(80L, 99L));
        version.setReviewStatus("APPROVED");
        version.setExpireAt(LocalDateTime.now().minusMinutes(1));
        assertServiceError("供货资格已过期，不能生效", () -> service.activateApply(80L, 99L));
        version.setExpireAt(expireAt);
        apply.setApplyStatus("DRAFT");
        assertServiceError("当前状态不允许生效供货资格申请", () -> service.activateApply(80L, 99L));
    }

    @Test
    void cancelApplyRevokesPendingVersionAndWithdrawsNewQualification()
    {
        ScmSupplierSupplyQualificationApply apply = apply(80L, 70L, 72L, "NEW", "SUBMITTED");
        ScmSupplierSupplyQualification qualification = qualification(70L, "PENDING_REVIEW", null, 1);
        ScmSupplierSupplyQualificationVersion version = version(72L, 70L, 1, "ALL", List.of(), List.of(),
                "SUBMITTED", "PENDING", LocalDateTime.of(2027, 12, 31, 23, 59, 59));
        when(applyMapper.selectByIdForUpdate(80L)).thenReturn(apply);
        when(qualificationMapper.selectByIdForUpdate(70L)).thenReturn(qualification);
        when(versionMapper.selectByIdForUpdate(72L)).thenReturn(version);

        ApplyDetailVO result = service.cancelApply(80L, 99L);

        assertEquals("CANCELLED", apply.getApplyStatus());
        assertEquals("REVOKED", version.getVersionStatus());
        assertEquals("WITHDRAWN", qualification.getQualificationStatus());
        assertEquals("CANCELLED", result.apply().applyStatus());

        apply.setApplyStatus("APPROVED");
        ServiceException notCancellable = assertThrows(ServiceException.class,
                () -> service.cancelApply(80L, 99L));
        assertEquals("当前状态不允许取消供货资格申请", notCancellable.getMessage());
    }

    @Test
    void qualificationDetailReturnsCurrentVersionAndCurrentScopes()
    {
        ScmSupplierSupplyQualification qualification = qualification(70L, "APPROVED", 71L, 1);
        qualification.setReceiveScopeType("SPECIFIED");
        ScmSupplierSupplyQualificationVersion version = version(71L, 70L, 1, "SPECIFIED",
                List.of(201L, 202L), List.of(new ShippingSiteSnapshot(60L, 1), new ShippingSiteSnapshot(61L, 0)),
                "APPROVED", "ACTIVE", LocalDateTime.of(2027, 12, 31, 23, 59, 59));
        when(qualificationMapper.selectById(70L)).thenReturn(qualification);
        when(versionMapper.selectById(71L)).thenReturn(version);
        when(receiveMapper.selectCurrentByQualificationId(70L)).thenReturn(List.of(
                receive(500L, 70L, 201L, 1), receive(501L, 70L, 202L, 1)));
        when(shippingMapper.selectActiveByQualificationId(70L)).thenReturn(List.of(
                shipping(600L, 70L, 60L, "ACTIVE", 1), shipping(601L, 70L, 61L, "ACTIVE", 0)));

        QualificationDetailVO detail = service.qualificationDetail(70L);

        assertEquals(70L, detail.qualification().id());
        assertEquals(71L, detail.currentVersion().id());
        assertEquals(List.of(201L, 202L), detail.currentVersion().receiveLocationIds());
        assertEquals(2, detail.receives().size());
        assertEquals(2, detail.shippings().size());
    }

    private void stubValidPrerequisites()
    {
        when(supplierMapper.selectById(10L)).thenReturn(supplier(10L, "APPROVED", "ACTIVE"));
        when(materialMapper.selectById(20L)).thenReturn(material(20L, 10L, 100L, "ACTIVE"));
        when(referenceQueryMapper.countUsableMaterial(100L)).thenReturn(1);
        when(sourceMapper.selectById(30L)).thenReturn(source(30L, "VERIFIED", "ACTIVE"));
        when(sourceRelMapper.selectById(40L)).thenReturn(relation(40L, 10L, 30L, "ACTIVE", 1, 2));
        when(sourceSiteMapper.selectById(50L)).thenReturn(sourceSite(50L, 30L, "ACTIVE", "VERIFIED"));
        when(referenceQueryMapper.countUsableReceiveLocation(201L)).thenReturn(1);
        when(referenceQueryMapper.countUsableReceiveLocation(202L)).thenReturn(1);
        when(supplierSiteMapper.selectById(60L)).thenReturn(supplierSite(60L, 10L, "ACTIVE"));
        when(supplierSiteMapper.selectById(61L)).thenReturn(supplierSite(61L, 10L, "ACTIVE"));
        when(siteUsageMapper.countCurrentShippingUsage(60L)).thenReturn(1);
        when(siteUsageMapper.countCurrentShippingUsage(61L)).thenReturn(1);
    }

    private static void assertServiceError(String message, org.junit.jupiter.api.function.Executable executable)
    {
        ServiceException ex = assertThrows(ServiceException.class, executable);
        assertEquals(message, ex.getMessage());
    }

    private static ScmSupplier supplier(Long id, String admissionStatus, String cooperationStatus)
    {
        ScmSupplier supplier = new ScmSupplier();
        supplier.setId(id);
        supplier.setDeleted(0);
        supplier.setAdmissionStatus(admissionStatus);
        supplier.setCooperationStatus(cooperationStatus);
        return supplier;
    }

    private static ScmSupplierMaterial material(Long id, Long supplierId, Long materialId, String status)
    {
        ScmSupplierMaterial material = new ScmSupplierMaterial();
        material.setId(id);
        material.setSupplierId(supplierId);
        material.setMaterialId(materialId);
        material.setCooperationType("SUPPLY");
        material.setCooperationStatus(status);
        material.setCreatedAt(LocalDateTime.now().minusDays(1));
        return material;
    }

    private static ScmSupplierSource source(Long id, String verificationStatus, String cooperationStatus)
    {
        ScmSupplierSource source = new ScmSupplierSource();
        source.setId(id);
        source.setVerificationStatus(verificationStatus);
        source.setCooperationStatus(cooperationStatus);
        return source;
    }

    private static ScmSupplierSourceRelation relation(Long id, Long supplierId, Long sourceId,
            String relationshipStatus, Integer isCurrent, Integer versionNo)
    {
        ScmSupplierSourceRelation relation = new ScmSupplierSourceRelation();
        relation.setId(id);
        relation.setSupplierId(supplierId);
        relation.setSourceId(sourceId);
        relation.setRelationshipStatus(relationshipStatus);
        relation.setIsCurrent(isCurrent);
        relation.setVersionNo(versionNo);
        relation.setEffectiveAt(LocalDateTime.now().minusDays(10));
        relation.setExpireAt(LocalDateTime.now().plusDays(100));
        return relation;
    }

    private static ScmSupplierSourceSite sourceSite(Long id, Long sourceId, String siteStatus,
            String verificationStatus)
    {
        ScmSupplierSourceSite site = new ScmSupplierSourceSite();
        site.setId(id);
        site.setSourceId(sourceId);
        site.setSiteStatus(siteStatus);
        site.setVerificationStatus(verificationStatus);
        return site;
    }

    private static ScmSupplierSite supplierSite(Long id, Long supplierId, String status)
    {
        ScmSupplierSite site = new ScmSupplierSite();
        site.setId(id);
        site.setSupplierId(supplierId);
        site.setStatus(status);
        return site;
    }

    private static ScmSupplierSupplyQualification qualification(Long id, String status, Long currentVersionId,
            Integer version)
    {
        ScmSupplierSupplyQualification qualification = new ScmSupplierSupplyQualification();
        qualification.setId(id);
        qualification.setQualificationCode("SCM-SQ-202612-000001");
        qualification.setSupplierId(10L);
        qualification.setSupplierMaterialId(20L);
        qualification.setMaterialId(100L);
        qualification.setSourceId(30L);
        qualification.setSourceRelId(40L);
        qualification.setSourceRelVersionNo(2);
        qualification.setSourceSiteId(50L);
        qualification.setReceiveScopeType("SPECIFIED");
        qualification.setQualificationStatus(status);
        qualification.setCurrentVersionId(currentVersionId);
        qualification.setVersion(version);
        return qualification;
    }

    private static ScmSupplierSupplyQualificationVersion version(Long id, Long qualificationId, Integer versionNo,
            String receiveScopeType, List<Long> receiveLocationIds, List<ShippingSiteSnapshot> shippingSites,
            String reviewStatus, String versionStatus, LocalDateTime expireAt)
    {
        SupplySnapshot snapshot = new SupplySnapshot("SCM-SQ-202612-000001", 10L, 20L, 100L, 30L, 40L, 2,
                50L, receiveScopeType, receiveLocationIds, shippingSites,
                expireAt == null ? null : expireAt.format(java.time.format.DateTimeFormatter.ofPattern(
                        "yyyy-MM-dd HH:mm:ss")));
        com.bory.scm.supplier.master.support.ScmSnapshotSupport.Snapshot built =
                ScmSupplierSupplySnapshots.build(snapshot);
        ScmSupplierSupplyQualificationVersion version = new ScmSupplierSupplyQualificationVersion();
        version.setId(id);
        version.setSupplyQualificationId(qualificationId);
        version.setVersionNo(versionNo);
        version.setSupplierId(10L);
        version.setMaterialId(100L);
        version.setSourceId(30L);
        version.setSourceRelId(40L);
        version.setSourceRelVersionNo(2);
        version.setSourceSiteId(50L);
        version.setReceiveScopeType(receiveScopeType);
        version.setQualificationSnapshot(built.json());
        version.setSnapshotSchemaVersion(1);
        version.setSnapshotDigest(built.digest());
        version.setReviewStatus(reviewStatus);
        version.setVersionStatus(versionStatus);
        version.setExpireAt(expireAt);
        version.setCreatedAt(LocalDateTime.now().minusDays(1));
        return version;
    }

    private static ScmSupplierSupplyQualificationApply apply(Long id, Long qualificationId, Long versionId,
            String applyType, String status)
    {
        ScmSupplierSupplyQualificationApply apply = new ScmSupplierSupplyQualificationApply();
        apply.setId(id);
        apply.setApplyCode("SCM-SA-202612-000001");
        apply.setSupplyQualificationId(qualificationId);
        apply.setSupplierId(10L);
        apply.setSupplierMaterialId(20L);
        apply.setMaterialId(100L);
        apply.setSourceId(30L);
        apply.setSourceRelId(40L);
        apply.setSourceSiteId(50L);
        apply.setApplyType(applyType);
        apply.setProposedVersionId(versionId);
        apply.setApplyStatus(status);
        apply.setApplicantId(99L);
        apply.setApplyReason("申请原因");
        apply.setCreatedAt(LocalDateTime.now().minusHours(1));
        return apply;
    }

    private static ScmSupplierSupplyQualificationReceive receive(Long id, Long qualificationId, Long locationId,
            Integer isCurrent)
    {
        ScmSupplierSupplyQualificationReceive receive = new ScmSupplierSupplyQualificationReceive();
        receive.setId(id);
        receive.setSupplyQualificationId(qualificationId);
        receive.setReceiveLocationId(locationId);
        receive.setIsCurrent(isCurrent);
        receive.setEffectiveAt(LocalDateTime.now().minusDays(10));
        receive.setCreatedAt(LocalDateTime.now().minusDays(10));
        return receive;
    }

    private static ScmSupplierSupplyShipping shipping(Long id, Long qualificationId, Long supplierSiteId,
            String status, Integer isPrimary)
    {
        ScmSupplierSupplyShipping shipping = new ScmSupplierSupplyShipping();
        shipping.setId(id);
        shipping.setSupplyQualificationId(qualificationId);
        shipping.setSupplierSiteId(supplierSiteId);
        shipping.setShippingStatus(status);
        shipping.setIsPrimary(isPrimary);
        shipping.setEffectiveAt(LocalDateTime.now().minusDays(10));
        shipping.setCreatedAt(LocalDateTime.now().minusDays(10));
        return shipping;
    }
}
