package com.bory.scm.supplier.master.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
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
import com.bory.scm.supplier.master.domain.ScmSupplierCategory;
import com.bory.scm.supplier.master.domain.ScmSupplierCategoryRel;
import com.bory.scm.supplier.master.domain.ScmSupplierProfileVersion;
import com.bory.scm.supplier.master.dto.ScmSupplierMasterDtos;
import com.bory.scm.supplier.master.mapper.ScmSupplierCategoryMapper;
import com.bory.scm.supplier.master.mapper.ScmSupplierCategoryRelMapper;
import com.bory.scm.supplier.master.mapper.ScmSupplierMapper;
import com.bory.scm.supplier.master.mapper.ScmSupplierProfileVersionMapper;
import com.bory.scm.supplier.master.support.ScmNumberService;
import com.bory.scm.supplier.master.support.SupplierRegistrationCipher;
import com.bory.scm.supplier.master.vo.ScmSupplierVOs.DetailVO;
import com.bory.scm.supplier.master.vo.ScmSupplierVOs.SupplierVO;

class ScmSupplierMasterServiceImplTest
{
    private ScmSupplierMapper supplierMapper;
    private ScmSupplierProfileVersionMapper profileVersionMapper;
    private ScmSupplierCategoryMapper categoryMapper;
    private ScmSupplierCategoryRelMapper categoryRelMapper;
    private ScmNumberService numberService;
    private SupplierRegistrationCipher registrationCipher;
    private ScmSupplierMasterServiceImpl service;

    @BeforeEach
    void setUp()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, ScmSupplier.class);
        TableInfoHelper.initTableInfo(assistant, ScmSupplierCategory.class);
        TableInfoHelper.initTableInfo(assistant, ScmSupplierCategoryRel.class);
        supplierMapper = mock(ScmSupplierMapper.class);
        profileVersionMapper = mock(ScmSupplierProfileVersionMapper.class);
        categoryMapper = mock(ScmSupplierCategoryMapper.class);
        categoryRelMapper = mock(ScmSupplierCategoryRelMapper.class);
        numberService = mock(ScmNumberService.class);
        registrationCipher = mock(SupplierRegistrationCipher.class);
        when(numberService.next(eq("SCM_SUPPLIER"), anyLong())).thenReturn("SCM-SUP-000001");
        service = new ScmSupplierMasterServiceImpl(supplierMapper, profileVersionMapper, categoryMapper,
                categoryRelMapper, numberService, registrationCipher);
    }

    @Test
    void createAppliesDefaultsGeneratesNumberAndRecordsInitialSnapshot()
    {
        ScmSupplierCategory subject = category(11L, "C-SUBJECT", "主体性质", "SUBJECT_NATURE", "ACTIVE");
        ScmSupplierCategory scope = category(12L, "C-SCOPE", "经营品类", "BUSINESS_SCOPE", "ACTIVE");
        when(categoryMapper.selectBatchIds(anyCollection())).thenReturn(List.of(subject, scope));
        when(categoryRelMapper.expireCurrent(anyLong(), any())).thenReturn(1);
        when(categoryRelMapper.insert(any(ScmSupplierCategoryRel.class))).thenReturn(1);
        when(profileVersionMapper.insert(any(ScmSupplierProfileVersion.class))).thenReturn(1);
        when(registrationCipher.encrypt("9131-0000 abc")).thenReturn("ENCRYPTED");
        when(registrationCipher.hash("9131-0000 abc")).thenReturn("HASH");
        List<ScmSupplier> inserted = new ArrayList<>();
        when(supplierMapper.insert(any(ScmSupplier.class))).thenAnswer(inv -> {
            inserted.add(inv.getArgument(0));
            return 1;
        });

        ScmSupplierMasterDtos.SaveRequest request = request("测试供应商", "cn", "uscc", "9131-0000 abc",
                1,
                List.of(new ScmSupplierMasterDtos.CategorySelection(11L, null),
                        new ScmSupplierMasterDtos.CategorySelection(12L, 0)));
        SupplierVO vo = service.create(request, 99L);

        ScmSupplier saved = inserted.get(0);
        assertNotNull(saved.getId());
        assertEquals("SCM-SUP-000001", saved.getSupplierCode());
        assertEquals("测试供应商", saved.getSupplierName());
        assertEquals("DRAFT", saved.getAdmissionStatus());
        assertEquals("NOT_STARTED", saved.getCooperationStatus());
        assertEquals("LOW", saved.getRiskLevel());
        assertEquals("NORMAL", saved.getManagementLevelCode());
        assertEquals("DRAFT", saved.getSupplierStatus());
        assertEquals(1, saved.getProfileVersion());
        assertNotNull(saved.getCurrentProfileVersionId());
        assertEquals(99L, saved.getCreatedBy());
        assertEquals(99L, saved.getUpdatedBy());
        assertEquals(0, saved.getDeleted());
        assertEquals("CN", saved.getRegistrationCountryCode());
        assertEquals("USCC", saved.getRegistrationType());
        assertEquals("ENCRYPTED", saved.getRegistrationNoEncrypted());
        assertEquals("HASH", saved.getRegistrationNoHash());
        verify(numberService).next("SCM_SUPPLIER", saved.getId());
        verify(registrationCipher).encrypt("9131-0000 abc");
        verify(registrationCipher).hash("9131-0000 abc");

        assertTrue(vo.hasRegistrationNo());
        assertEquals("SCM-SUP-000001", vo.supplierCode());
        assertEquals(1, vo.profileVersion());

        ArgumentCaptor<ScmSupplierProfileVersion> versionCaptor =
                ArgumentCaptor.forClass(ScmSupplierProfileVersion.class);
        verify(profileVersionMapper).insert(versionCaptor.capture());
        ScmSupplierProfileVersion version = versionCaptor.getValue();
        assertEquals(saved.getCurrentProfileVersionId(), version.getId());
        assertEquals(saved.getId(), version.getSupplierId());
        assertEquals(1, version.getVersionNo());
        assertEquals(1, version.getSnapshotSchemaVersion());
        assertEquals("初始建档", version.getChangeReason());
        assertEquals(99L, version.getCreatedBy());
        assertNotNull(version.getEffectiveAt());
        assertTrue(version.getProfileSnapshot().contains("\"supplierName\":\"测试供应商\""));
        assertTrue(version.getProfileSnapshot().contains("\"profileVersion\":1"));
        assertTrue(version.getProfileSnapshot().contains("\"hasRegistrationNo\":true"));
        assertFalse(version.getProfileSnapshot().contains("9131"));
        assertFalse(version.getProfileSnapshot().contains("ENCRYPTED"));
        assertFalse(version.getProfileSnapshot().contains("HASH"));
        assertTrue(version.getSnapshotDigest().matches("[0-9a-f]{64}"));

        ArgumentCaptor<ScmSupplierCategoryRel> relCaptor = ArgumentCaptor.forClass(ScmSupplierCategoryRel.class);
        verify(categoryRelMapper, org.mockito.Mockito.times(2)).insert(relCaptor.capture());
        List<ScmSupplierCategoryRel> rels = relCaptor.getAllValues();
        assertEquals(11L, rels.get(0).getCategoryId());
        assertEquals(1, rels.get(0).getIsPrimary());
        assertEquals(12L, rels.get(1).getCategoryId());
        assertEquals(1, rels.get(1).getIsPrimary());
        assertEquals("SUBJECT_NATURE", rels.get(0).getCategoryDimension());
        assertEquals("BUSINESS_SCOPE", rels.get(1).getCategoryDimension());
        assertEquals(1, rels.get(0).getIsCurrent());
        assertNull(rels.get(0).getExpireAt());
        assertEquals(99L, rels.get(0).getCreatedBy());
        verify(categoryRelMapper).expireCurrent(eq(saved.getId()), any(LocalDateTime.class));
    }

    @Test
    void createApprovedSetsApprovedAdmissionAndInitialStatus()
    {
        List<ScmSupplier> inserted = new ArrayList<>();
        when(supplierMapper.insert(any(ScmSupplier.class))).thenAnswer(inv -> {
            inserted.add(inv.getArgument(0));
            return 1;
        });
        when(profileVersionMapper.insert(any(ScmSupplierProfileVersion.class))).thenReturn(1);

        ScmSupplierMasterDtos.SaveRequest base = request("准入通过供应商", null, null, null, null, null);
        ScmSupplierMasterDtos.SaveRequest request = new ScmSupplierMasterDtos.SaveRequest(
                base.supplierName(), base.supplierNameEn(), base.supplierShortName(),
                base.registrationCountryCode(), base.registrationType(), base.registrationNo(),
                base.legalRepresentative(), base.registeredAddress(), base.businessAddress(),
                base.establishmentDate(), base.registeredCapital(), base.registeredCapitalCurrency(),
                base.businessScope(), base.remark(), base.categories(), base.profileVersion(),
                "准入申请通过：ADM-1");
        SupplierVO vo = service.createApproved(request, 88L);

        ScmSupplier saved = inserted.get(0);
        assertEquals("APPROVED", saved.getAdmissionStatus());
        assertEquals("APPROVED", saved.getSupplierStatus());
        assertEquals("NOT_STARTED", saved.getCooperationStatus());
        assertEquals("准入申请通过：ADM-1", captureVersionReason());
        assertEquals("APPROVED", vo.admissionStatus());
    }

    private String captureVersionReason()
    {
        ArgumentCaptor<ScmSupplierProfileVersion> captor =
                ArgumentCaptor.forClass(ScmSupplierProfileVersion.class);
        verify(profileVersionMapper).insert(captor.capture());
        return captor.getValue().getChangeReason();
    }

    @Test
    void createAutoAssignsFirstCategoryAsPrimaryPerDimension()
    {
        ScmSupplierCategory first = category(21L, "C-A", "分类A", "SUBJECT_NATURE", "ACTIVE");
        ScmSupplierCategory second = category(22L, "C-B", "分类B", "SUBJECT_NATURE", "ACTIVE");
        when(categoryMapper.selectBatchIds(anyCollection())).thenReturn(List.of(first, second));
        when(categoryRelMapper.expireCurrent(anyLong(), any())).thenReturn(0);
        List<ScmSupplierCategoryRel> rels = new ArrayList<>();
        when(categoryRelMapper.insert(any(ScmSupplierCategoryRel.class))).thenAnswer(inv -> {
            rels.add(inv.getArgument(0));
            return 1;
        });
        when(profileVersionMapper.insert(any(ScmSupplierProfileVersion.class))).thenReturn(1);
        when(supplierMapper.insert(any(ScmSupplier.class))).thenReturn(1);

        service.create(request("多分类供应商", null, null, null, 1,
                List.of(new ScmSupplierMasterDtos.CategorySelection(21L, 0),
                        new ScmSupplierMasterDtos.CategorySelection(22L, null))), 99L);

        assertEquals(2, rels.size());
        assertEquals(1, rels.get(0).getIsPrimary());
        assertEquals(0, rels.get(1).getIsPrimary());
    }

    @Test
    void createRejectsIncompleteRegistrationIdentity()
    {
        when(supplierMapper.insert(any(ScmSupplier.class))).thenReturn(1);

        ServiceException missingIdentity = assertThrows(ServiceException.class,
                () -> service.create(request("供应商A", null, null, "91310000ABC", null, null), 99L));
        assertEquals("填写注册编号时必须同时填写注册国家/地区和注册证件类型", missingIdentity.getMessage());

        ServiceException missingNumber = assertThrows(ServiceException.class,
                () -> service.create(request("供应商B", "CN", "USCC", null, null, null), 99L));
        assertEquals("填写注册国家/地区或证件类型时必须同时填写注册编号", missingNumber.getMessage());

        verify(supplierMapper, never()).insert(any(ScmSupplier.class));
        verify(registrationCipher, never()).encrypt(any());
    }

    @Test
    void createRejectsDuplicateRegistrationBeforeInsert()
    {
        when(registrationCipher.encrypt("91310000ABC")).thenReturn("ENC");
        when(registrationCipher.hash("91310000ABC")).thenReturn("HASH");
        when(supplierMapper.selectCount(any())).thenReturn(1L);

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.create(request("重复供应商", "CN", "USCC", "91310000ABC", null, null), 99L));
        assertEquals("该注册编号已存在对应供应商，请勿重复建档", e.getMessage());
        verify(supplierMapper, never()).insert(any(ScmSupplier.class));
        verify(profileVersionMapper, never()).insert(any(ScmSupplierProfileVersion.class));
    }

    @Test
    void createMapsUniqueIndexViolationToConflict()
    {
        when(supplierMapper.insert(any(ScmSupplier.class))).thenThrow(new DuplicateKeyException("uk_supplier"));

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.create(request("供应商", null, null, null, null, null), 99L));
        assertEquals(HttpStatus.CONFLICT, e.getCode());
        assertEquals("供应商编码或注册编号已存在，请刷新后重试", e.getMessage());
        verify(profileVersionMapper, never()).insert(any(ScmSupplierProfileVersion.class));
    }

    @Test
    void updateRejectsMissingOrMismatchedProfileVersionWithConflict()
    {
        ScmSupplier existing = supplier(10L, 2);
        when(supplierMapper.selectByIdForUpdate(10L)).thenReturn(existing);

        ServiceException missing = assertThrows(ServiceException.class,
                () -> service.update(10L, request("新名称", null, null, null, null, null), 99L));
        assertEquals(HttpStatus.CONFLICT, missing.getCode());
        assertEquals("请求缺少供应商档案的版本号，请刷新页面后重试", missing.getMessage());

        ServiceException mismatch = assertThrows(ServiceException.class,
                () -> service.update(10L, request("新名称", null, null, null, 1, null), 99L));
        assertEquals(HttpStatus.CONFLICT, mismatch.getCode());
        assertEquals("供应商档案已被他人修改，请刷新后重试", mismatch.getMessage());
        verify(supplierMapper, never()).updateById(any(ScmSupplier.class));
        verify(profileVersionMapper, never()).insert(any(ScmSupplierProfileVersion.class));
    }

    @Test
    void updateIncrementsVersionClearsOptionalFieldsAndKeepsRegistrationWhenOmitted()
    {
        ScmSupplier existing = supplier(10L, 1);
        existing.setSupplierNameEn("OLD EN");
        existing.setRegistrationCountryCode("CN");
        existing.setRegistrationType("USCC");
        existing.setRegistrationNoEncrypted("OLD-ENC");
        existing.setRegistrationNoHash("OLD-HASH");
        existing.setCooperationStatus("ACTIVE");
        Long oldVersionId = existing.getCurrentProfileVersionId();
        when(supplierMapper.selectByIdForUpdate(10L)).thenReturn(existing);
        when(supplierMapper.updateById(any(ScmSupplier.class))).thenReturn(1);
        ScmSupplierCategory category = category(11L, "C-SUBJECT", "主体性质", "SUBJECT_NATURE", "ACTIVE");
        when(categoryMapper.selectBatchIds(anyCollection())).thenReturn(List.of(category));
        when(categoryRelMapper.expireCurrent(anyLong(), any())).thenReturn(1);
        when(categoryRelMapper.insert(any(ScmSupplierCategoryRel.class))).thenReturn(1);
        when(profileVersionMapper.insert(any(ScmSupplierProfileVersion.class))).thenReturn(1);

        ScmSupplierMasterDtos.SaveRequest request = new ScmSupplierMasterDtos.SaveRequest(
                " 新名称 ", null, null, null, null, null, null, null, null, null,
                new BigDecimal("100.50"), "usd", " 新经营范围 ", "新备注",
                List.of(new ScmSupplierMasterDtos.CategorySelection(11L, null)),
                1, " 基本信息变更 ");
        SupplierVO vo = service.update(10L, request, 99L);

        assertEquals(2, existing.getProfileVersion());
        assertNotEquals(oldVersionId, existing.getCurrentProfileVersionId());
        assertEquals("新名称", existing.getSupplierName());
        assertNull(existing.getSupplierNameEn());
        assertEquals("USD", existing.getRegisteredCapitalCurrency());
        assertEquals("ACTIVE", existing.getSupplierStatus());
        assertEquals("CN", existing.getRegistrationCountryCode());
        assertEquals("USCC", existing.getRegistrationType());
        assertEquals("OLD-ENC", existing.getRegistrationNoEncrypted());
        assertEquals("OLD-HASH", existing.getRegistrationNoHash());
        assertEquals(99L, existing.getUpdatedBy());
        verify(registrationCipher, never()).encrypt(any());
        verify(supplierMapper).updateById(existing);
        verify(categoryRelMapper).expireCurrent(eq(10L), any(LocalDateTime.class));

        ArgumentCaptor<ScmSupplierProfileVersion> versionCaptor =
                ArgumentCaptor.forClass(ScmSupplierProfileVersion.class);
        verify(profileVersionMapper).insert(versionCaptor.capture());
        ScmSupplierProfileVersion version = versionCaptor.getValue();
        assertEquals(existing.getCurrentProfileVersionId(), version.getId());
        assertEquals(2, version.getVersionNo());
        assertEquals("基本信息变更", version.getChangeReason());
        assertTrue(version.getProfileSnapshot().contains("\"supplierName\":\"新名称\""));
        assertTrue(version.getProfileSnapshot().contains("\"profileVersion\":2"));
        assertTrue(version.getProfileSnapshot().contains("\"categoryId\":11"));
        assertEquals(2, vo.profileVersion());
        assertEquals("新名称", vo.supplierName());
    }

    @Test
    void applyChangeRecordsChangeIdAndIncrementsProfileVersion()
    {
        ScmSupplier existing = supplier(10L, 2);
        when(supplierMapper.selectByIdForUpdate(10L)).thenReturn(existing);
        when(supplierMapper.updateById(any(ScmSupplier.class))).thenReturn(1);
        when(profileVersionMapper.insert(any(ScmSupplierProfileVersion.class))).thenReturn(1);

        SupplierVO vo = service.applyChange(10L, new ScmSupplierMasterDtos.SaveRequest(
                "新名称", null, null, null, null, null, null, null, null, null,
                null, null, null, null, null, 2, "变更生效"), 777L, 99L);

        assertEquals(3, existing.getProfileVersion());
        assertEquals(3, vo.profileVersion());
        ArgumentCaptor<ScmSupplierProfileVersion> versionCaptor =
                ArgumentCaptor.forClass(ScmSupplierProfileVersion.class);
        verify(profileVersionMapper).insert(versionCaptor.capture());
        ScmSupplierProfileVersion version = versionCaptor.getValue();
        assertEquals(777L, version.getChangeId());
        assertEquals(3, version.getVersionNo());
        assertEquals("变更生效", version.getChangeReason());
    }

    @Test
    void updateKeepsCurrentCategoriesWhenCategoriesOmitted()
    {
        ScmSupplier existing = supplier(10L, 1);
        when(supplierMapper.selectByIdForUpdate(10L)).thenReturn(existing);
        when(supplierMapper.updateById(any(ScmSupplier.class))).thenReturn(1);
        ScmSupplierCategoryRel current = new ScmSupplierCategoryRel();
        current.setId(500L);
        current.setSupplierId(10L);
        current.setCategoryId(11L);
        current.setCategoryDimension("SUBJECT_NATURE");
        current.setIsPrimary(1);
        current.setIsCurrent(1);
        current.setEffectiveAt(LocalDateTime.now().minusDays(1));
        when(categoryRelMapper.selectList(any())).thenReturn(List.of(current));
        when(categoryMapper.selectBatchIds(anyCollection())).thenReturn(
                List.of(category(11L, "C-SUBJECT", "主体性质", "SUBJECT_NATURE", "ACTIVE")));
        when(profileVersionMapper.insert(any(ScmSupplierProfileVersion.class))).thenReturn(1);

        service.update(10L, new ScmSupplierMasterDtos.SaveRequest(
                "新名称", null, null, null, null, null, null, null, null, null,
                null, null, null, null, null, 1, null), 99L);

        verify(categoryRelMapper, never()).expireCurrent(anyLong(), any());
        verify(categoryRelMapper, never()).insert(any(ScmSupplierCategoryRel.class));
        ArgumentCaptor<ScmSupplierProfileVersion> versionCaptor =
                ArgumentCaptor.forClass(ScmSupplierProfileVersion.class);
        verify(profileVersionMapper).insert(versionCaptor.capture());
        assertTrue(versionCaptor.getValue().getProfileSnapshot().contains("\"categoryId\":11"));
    }

    @Test
    void updateRejectsDuplicateCategorySelection()
    {
        when(supplierMapper.selectByIdForUpdate(10L)).thenReturn(supplier(10L, 1));

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.update(10L, request("名称", null, null, null, 1,
                        List.of(new ScmSupplierMasterDtos.CategorySelection(11L, null),
                                new ScmSupplierMasterDtos.CategorySelection(11L, 0))), 99L));
        assertEquals("同一分类不能重复选择", e.getMessage());
        verify(supplierMapper, never()).updateById(any(ScmSupplier.class));
        verify(categoryRelMapper, never()).expireCurrent(anyLong(), any());
    }

    @Test
    void updateRejectsInactiveCategoryBeforeExpiringCurrentRelations()
    {
        when(supplierMapper.selectByIdForUpdate(10L)).thenReturn(supplier(10L, 1));
        when(categoryMapper.selectBatchIds(anyCollection())).thenReturn(
                List.of(category(11L, "C-OFF", "停用分类", "SUBJECT_NATURE", "INACTIVE")));

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.update(10L, request("名称", null, null, null, 1,
                        List.of(new ScmSupplierMasterDtos.CategorySelection(11L, null))), 99L));
        assertEquals("供应商分类已停用：停用分类", e.getMessage());
        verify(categoryRelMapper, never()).expireCurrent(anyLong(), any());
        verify(supplierMapper, never()).updateById(any(ScmSupplier.class));
    }

    @Test
    void updateRejectsMultiplePrimaryCategoriesInSameDimension()
    {
        when(supplierMapper.selectByIdForUpdate(10L)).thenReturn(supplier(10L, 1));
        when(categoryMapper.selectBatchIds(anyCollection())).thenReturn(List.of(
                category(11L, "C-1", "分类1", "SUBJECT_NATURE", "ACTIVE"),
                category(12L, "C-2", "分类2", "SUBJECT_NATURE", "ACTIVE")));

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.update(10L, request("名称", null, null, null, 1,
                        List.of(new ScmSupplierMasterDtos.CategorySelection(11L, 1),
                                new ScmSupplierMasterDtos.CategorySelection(12L, 1))), 99L));
        assertEquals("同一分类维度只能指定一个主要分类：SUBJECT_NATURE", e.getMessage());
        verify(categoryRelMapper, never()).expireCurrent(anyLong(), any());
        verify(supplierMapper, never()).updateById(any(ScmSupplier.class));
    }

    @Test
    void updateMapsUniqueIndexViolationToConflict()
    {
        ScmSupplier existing = supplier(10L, 1);
        when(supplierMapper.selectByIdForUpdate(10L)).thenReturn(existing);
        when(supplierMapper.updateById(any(ScmSupplier.class))).thenThrow(new DuplicateKeyException("uk"));
        when(profileVersionMapper.insert(any(ScmSupplierProfileVersion.class))).thenReturn(1);

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.update(10L, request("名称", null, null, null, 1, null), 99L));
        assertEquals(HttpStatus.CONFLICT, e.getCode());
        assertEquals("该注册编号已存在对应供应商，请刷新后重试", e.getMessage());
    }

    @Test
    void detailReturnsNotFoundWhenMissing()
    {
        when(supplierMapper.selectById(404L)).thenReturn(null);
        ServiceException e = assertThrows(ServiceException.class, () -> service.detail(404L));
        assertEquals(HttpStatus.NOT_FOUND, e.getCode());
    }

    @Test
    void detailReturnsSupplierAndCurrentCategories()
    {
        when(supplierMapper.selectById(10L)).thenReturn(supplier(10L, 1));
        ScmSupplierCategoryRel current = new ScmSupplierCategoryRel();
        current.setId(500L);
        current.setSupplierId(10L);
        current.setCategoryId(11L);
        current.setCategoryDimension("SUBJECT_NATURE");
        current.setIsPrimary(1);
        current.setIsCurrent(1);
        current.setEffectiveAt(LocalDateTime.now());
        when(categoryRelMapper.selectList(any())).thenReturn(List.of(current));
        when(categoryMapper.selectBatchIds(anyCollection())).thenReturn(
                List.of(category(11L, "C-SUBJECT", "主体性质", "SUBJECT_NATURE", "ACTIVE")));

        DetailVO detail = service.detail(10L);

        assertEquals(10L, detail.supplier().id());
        assertEquals(1, detail.categories().size());
        assertEquals("C-SUBJECT", detail.categories().get(0).categoryCode());
        assertEquals("主体性质", detail.categories().get(0).categoryName());
    }

    @Test
    void pageRejectsInvalidStatusFilter()
    {
        ScmSupplierMasterDtos.Query query = new ScmSupplierMasterDtos.Query();
        query.setRiskLevel("BAD");
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.page(new Page<>(1, 10), query));
        assertEquals("风险等级取值不合法：BAD", e.getMessage());
        verify(supplierMapper, never()).selectPage(any(), any());
    }

    @Test
    void pageReturnsEmptyWhenCategoryFilterMatchesNoCurrentRelation()
    {
        ScmSupplierMasterDtos.Query query = new ScmSupplierMasterDtos.Query();
        query.setCategoryId(999L);
        when(categoryRelMapper.selectList(any())).thenReturn(List.of());

        var page = service.page(new Page<>(1, 10), query);

        assertEquals(0, page.getTotal());
        assertTrue(page.getRecords().isEmpty());
        verify(supplierMapper, never()).selectPage(any(), any());
    }

    @Test
    void pageMapsRecordsWithoutExposingEncryptedRegistration()
    {
        ScmSupplier supplier = supplier(10L, 1);
        supplier.setRegistrationNoEncrypted("ENC");
        supplier.setRegistrationNoHash("HASH");
        Page<ScmSupplier> result = new Page<>(1, 10, 1);
        result.setRecords(List.of(supplier));
        when(supplierMapper.selectPage(any(), any())).thenReturn(result);

        var page = service.page(new Page<>(1, 10), new ScmSupplierMasterDtos.Query());

        assertEquals(1, page.getTotal());
        SupplierVO vo = page.getRecords().get(0);
        assertEquals(10L, vo.id());
        assertTrue(vo.hasRegistrationNo());
    }

    private static ScmSupplierMasterDtos.SaveRequest request(String name, String country, String type, String regNo,
            Integer profileVersion, List<ScmSupplierMasterDtos.CategorySelection> categories)
    {
        return new ScmSupplierMasterDtos.SaveRequest(name, null, null, country, type, regNo,
                "法人", "注册地址", "经营地址", LocalDate.of(2020, 1, 1), new BigDecimal("1000.00"),
                "CNY", "经营范围", "备注", categories, profileVersion, null);
    }

    private static ScmSupplier supplier(Long id, int profileVersion)
    {
        ScmSupplier supplier = new ScmSupplier();
        supplier.setId(id);
        supplier.setSupplierCode("SCM-SUP-000010");
        supplier.setSupplierName("旧名称");
        supplier.setAdmissionStatus("DRAFT");
        supplier.setCooperationStatus("NOT_STARTED");
        supplier.setRiskLevel("LOW");
        supplier.setManagementLevelCode("NORMAL");
        supplier.setSupplierStatus("DRAFT");
        supplier.setProfileVersion(profileVersion);
        supplier.setCurrentProfileVersionId(1000L);
        supplier.setCreatedBy(88L);
        supplier.setCreatedAt(LocalDateTime.of(2026, 12, 1, 10, 0));
        supplier.setUpdatedBy(88L);
        supplier.setUpdatedAt(LocalDateTime.of(2026, 12, 1, 10, 0));
        supplier.setDeleted(0);
        return supplier;
    }

    private static ScmSupplierCategory category(Long id, String code, String name, String dimension, String status)
    {
        ScmSupplierCategory category = new ScmSupplierCategory();
        category.setId(id);
        category.setCategoryCode(code);
        category.setCategoryName(name);
        category.setCategoryDimension(dimension);
        category.setStatus(status);
        category.setSortOrder(1);
        return category;
    }
}
