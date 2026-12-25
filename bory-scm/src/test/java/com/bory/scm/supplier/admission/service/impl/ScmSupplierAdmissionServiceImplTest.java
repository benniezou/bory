package com.bory.scm.supplier.admission.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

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
import com.bory.scm.supplier.admission.constants.ScmSupplierAdmissionConstants;
import com.bory.scm.supplier.admission.domain.ScmSupplierAdmission;
import com.bory.scm.supplier.admission.domain.ScmSupplierAdmissionReview;
import com.bory.scm.supplier.admission.domain.ScmSupplierAdmissionRule;
import com.bory.scm.supplier.admission.domain.ScmSupplierAdmissionRuleScope;
import com.bory.scm.supplier.admission.domain.ScmSupplierAdmissionRuleStep;
import com.bory.scm.supplier.admission.dto.ScmSupplierAdmissionDtos.AdmissionActionRequest;
import com.bory.scm.supplier.admission.dto.ScmSupplierAdmissionDtos.AdmissionQuery;
import com.bory.scm.supplier.admission.dto.ScmSupplierAdmissionDtos.AdmissionSaveRequest;
import com.bory.scm.supplier.admission.dto.ScmSupplierAdmissionDtos.CategorySelection;
import com.bory.scm.supplier.admission.dto.ScmSupplierAdmissionDtos.ReviewRequest;
import com.bory.scm.supplier.admission.mapper.ScmSupplierAdmissionMapper;
import com.bory.scm.supplier.admission.mapper.ScmSupplierAdmissionReviewMapper;
import com.bory.scm.supplier.admission.mapper.ScmSupplierAdmissionRuleMapper;
import com.bory.scm.supplier.admission.mapper.ScmSupplierAdmissionRuleScopeMapper;
import com.bory.scm.supplier.admission.mapper.ScmSupplierAdmissionRuleStepMapper;
import com.bory.scm.supplier.admission.vo.ScmSupplierAdmissionVOs.AdmissionVO;
import com.bory.scm.supplier.master.domain.ScmSupplier;
import com.bory.scm.supplier.master.domain.ScmSupplierCategory;
import com.bory.scm.supplier.master.dto.ScmSupplierMasterDtos;
import com.bory.scm.supplier.master.mapper.ScmSupplierCategoryMapper;
import com.bory.scm.supplier.master.mapper.ScmSupplierMapper;
import com.bory.scm.supplier.master.service.IScmSupplierMasterService;
import com.bory.scm.supplier.master.support.ScmNumberService;
import com.bory.scm.supplier.master.support.ScmSnapshotSupport;
import com.bory.scm.supplier.master.support.SupplierRegistrationCipher;
import com.bory.scm.supplier.master.vo.ScmSupplierVOs.SupplierVO;

class ScmSupplierAdmissionServiceImplTest
{
    private ScmSupplierAdmissionMapper admissionMapper;
    private ScmSupplierAdmissionRuleMapper ruleMapper;
    private ScmSupplierAdmissionRuleScopeMapper scopeMapper;
    private ScmSupplierAdmissionRuleStepMapper stepMapper;
    private ScmSupplierAdmissionReviewMapper reviewMapper;
    private ScmSupplierMapper supplierMapper;
    private ScmSupplierCategoryMapper categoryMapper;
    private IScmSupplierMasterService masterService;
    private ScmNumberService numberService;
    private SupplierRegistrationCipher registrationCipher;
    private ScmSupplierAdmissionServiceImpl service;
    private LocalDateTime now;

    @BeforeEach
    void setUp()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, ScmSupplierAdmission.class);
        TableInfoHelper.initTableInfo(assistant, ScmSupplierAdmissionRule.class);
        TableInfoHelper.initTableInfo(assistant, ScmSupplierAdmissionRuleScope.class);
        TableInfoHelper.initTableInfo(assistant, ScmSupplierAdmissionRuleStep.class);
        TableInfoHelper.initTableInfo(assistant, ScmSupplierAdmissionReview.class);
        admissionMapper = mock(ScmSupplierAdmissionMapper.class);
        ruleMapper = mock(ScmSupplierAdmissionRuleMapper.class);
        scopeMapper = mock(ScmSupplierAdmissionRuleScopeMapper.class);
        stepMapper = mock(ScmSupplierAdmissionRuleStepMapper.class);
        reviewMapper = mock(ScmSupplierAdmissionReviewMapper.class);
        supplierMapper = mock(ScmSupplierMapper.class);
        categoryMapper = mock(ScmSupplierCategoryMapper.class);
        masterService = mock(IScmSupplierMasterService.class);
        numberService = mock(ScmNumberService.class);
        registrationCipher = mock(SupplierRegistrationCipher.class);
        now = LocalDateTime.now();
        when(numberService.next(eq("SCM_ADMISSION"), anyLong())).thenReturn("SCM-AD-202612-000001");
        when(categoryMapper.selectBatchIds(anyCollection())).thenReturn(List.of(
                category(11L, "主体性质A", "SUBJECT_NATURE", "ACTIVE"),
                category(12L, "经营品类A", "BUSINESS_SCOPE", "ACTIVE")));
        when(registrationCipher.encrypt("9131-0000X")).thenReturn("ENC");
        when(registrationCipher.hash("9131-0000X")).thenReturn("HASH");
        service = new ScmSupplierAdmissionServiceImpl(admissionMapper, ruleMapper, scopeMapper, stepMapper,
                reviewMapper, supplierMapper, categoryMapper, masterService, numberService, registrationCipher);
    }

    @Test
    void createInternalDraftGeneratesCodeEncryptsRegistrationAndSanitizesOutput()
    {
        List<ScmSupplierAdmission> inserted = new ArrayList<>();
        when(admissionMapper.insert(any(ScmSupplierAdmission.class))).thenAnswer(inv -> {
            inserted.add(inv.getArgument(0));
            return 1;
        });

        AdmissionVO vo = service.createInternal(saveRequest(" 测试供应商 ", "9131-0000X", null, true), 99L);

        assertEquals(1, inserted.size());
        ScmSupplierAdmission saved = inserted.get(0);
        assertNotNull(saved.getId());
        assertEquals("SCM-AD-202612-000001", saved.getAdmissionCode());
        assertEquals("INTERNAL", saved.getApplicantType());
        assertEquals("99", saved.getApplicantId());
        assertNull(saved.getApplicantSupplierId());
        assertNull(saved.getSupplierId());
        assertEquals("测试供应商", saved.getProposedSupplierName());
        assertEquals("DRAFT", saved.getAdmissionStatus());
        assertNull(saved.getRuleId());
        assertNull(saved.getRuleVersionNo());
        assertNull(saved.getRuleSnapshot());
        assertNull(saved.getSubmittedAt());
        assertNull(saved.getAdmissionResultAt());
        assertNotNull(saved.getCreatedAt());
        assertNotNull(saved.getUpdatedAt());
        assertEquals("备注", saved.getRemark());
        verify(numberService).next("SCM_ADMISSION", saved.getId());
        verify(registrationCipher).encrypt("9131-0000X");
        verify(registrationCipher).hash("9131-0000X");
        verify(admissionMapper).countActiveByProposedName("测试供应商", null);

        assertTrue(saved.getProposedSupplierData().contains("\"registrationNoEncrypted\":\"ENC\""));
        assertTrue(saved.getProposedSupplierData().contains("\"registrationNoHash\":\"HASH\""));
        assertFalse(saved.getProposedSupplierData().contains("9131"));
        assertTrue(saved.getProposedSupplierData().contains("\"proposedSupplierName\":\"测试供应商\""));
        assertTrue(saved.getProposedSupplierData().contains("\"categoryDimension\":\"SUBJECT_NATURE\""));
        assertTrue(saved.getProposedSupplierData().contains("\"businessScopeCodes\":[\"WHOLESALE\"]"));
        assertTrue(saved.getProposedSupplierData().contains("\"materialCategoryIds\":[77]"));

        assertTrue(vo.hasRegistrationNo());
        assertFalse(vo.proposedSupplierData().contains("ENC"));
        assertFalse(vo.proposedSupplierData().contains("HASH"));
        assertFalse(vo.proposedSupplierData().contains("9131"));
        assertTrue(vo.proposedSupplierData().contains("\"hasRegistrationNo\":true"));
        assertEquals("DRAFT", vo.admissionStatus());
    }

    @Test
    void createInternalWithoutRegistrationSucceeds()
    {
        AdmissionVO vo = service.createInternal(saveRequest("无证件供应商", null, null, false), 99L);

        assertFalse(vo.hasRegistrationNo());
        verify(registrationCipher, never()).encrypt(any());
        verify(registrationCipher, never()).hash(any());
    }

    @Test
    void createInternalValidatesRegistrationIdentity()
    {
        assertEquals("填写注册国家/地区或证件类型时必须同时填写注册编号",
                assertThrows(ServiceException.class,
                        () -> service.createInternal(saveRequest("供应商", null, null, true), 99L)).getMessage());
        assertEquals("填写注册编号时必须同时填写注册国家/地区和注册证件类型",
                assertThrows(ServiceException.class,
                        () -> service.createInternal(new AdmissionSaveRequest(null, "供应商", null, null,
                                null, null, "9131-0000X", null, null, null, null, null, null, null,
                                null, List.of(), List.of(), List.of()), 99L)).getMessage());
    }

    @Test
    void createInternalRejectsInvalidRequestAndCategories()
    {
        assertEquals("申请企业名称不能为空",
                assertThrows(ServiceException.class,
                        () -> service.createInternal(saveRequest("  ", null, null, false), 99L)).getMessage());
        assertEquals("操作人不能为空",
                assertThrows(ServiceException.class,
                        () -> service.createInternal(saveRequest("供应商", null, null, false), null)).getMessage());
        assertEquals("同一分类不能重复选择",
                assertThrows(ServiceException.class, () -> service.createInternal(new AdmissionSaveRequest(
                        null, "供应商", null, null, null, null, null, null, null, null, null, null,
                        null, null, null,
                        List.of(new CategorySelection(11L, 1), new CategorySelection(11L, 0)),
                        List.of(), List.of()), 99L)).getMessage());
        assertEquals("供应商分类不存在：999",
                assertThrows(ServiceException.class, () -> service.createInternal(new AdmissionSaveRequest(
                        null, "供应商", null, null, null, null, null, null, null, null, null, null,
                        null, null, null,
                        List.of(new CategorySelection(999L, 1)),
                        List.of(), List.of()), 99L)).getMessage());
    }

    @Test
    void createInternalWithSupplierRejectsMissingOrDuplicateActiveAdmission()
    {
        when(supplierMapper.selectById(88L)).thenReturn(supplier(88L));
        when(admissionMapper.countActiveBySupplierId(eq(88L), anyCollection(), eq(null))).thenReturn(1L);

        ServiceException duplicate = assertThrows(ServiceException.class,
                () -> service.createInternal(saveRequest("测试供应商", "9131-0000X", 88L, true), 99L));
        assertEquals("该供应商已存在未完成的准入申请，请勿重复提交", duplicate.getMessage());
        verify(admissionMapper, never()).insert(any(ScmSupplierAdmission.class));

        when(supplierMapper.selectById(89L)).thenReturn(null);
        ServiceException missing = assertThrows(ServiceException.class,
                () -> service.createInternal(saveRequest("测试供应商", "9131-0000X", 89L, true), 99L));
        assertEquals("供应商不存在", missing.getMessage());
    }

    @Test
    void createPortalUsesAuthenticatedSupplierIdentity()
    {
        when(supplierMapper.selectById(55L)).thenReturn(supplier(55L));
        when(admissionMapper.insert(any(ScmSupplierAdmission.class))).thenAnswer(inv -> {
            ScmSupplierAdmission saved = inv.getArgument(0);
            assertEquals("PORTAL", saved.getApplicantType());
            assertEquals("portal-user-9", saved.getApplicantId());
            assertEquals(55L, saved.getApplicantSupplierId());
            assertEquals(55L, saved.getSupplierId());
            return 1;
        });

        service.createPortal(saveRequest("门户供应商", "9131-0000X", null, true), " portal-user-9 ", 55L);

        verify(supplierMapper).selectById(55L);
        verify(admissionMapper).countActiveBySupplierId(eq(55L), anyCollection(), eq(null));
    }

    @Test
    void createPortalRejectsMissingIdentityAndCrossSupplierRequest()
    {
        assertEquals("门户申请人标识不能为空",
                assertThrows(ServiceException.class,
                        () -> service.createPortal(saveRequest("门户供应商", null, null, false), " ", 55L)).getMessage());
        assertEquals("门户供应商身份不能为空",
                assertThrows(ServiceException.class,
                        () -> service.createPortal(saveRequest("门户供应商", null, null, false), "portal-user-9", null)).getMessage());

        when(supplierMapper.selectById(55L)).thenReturn(supplier(55L));
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.createPortal(saveRequest("门户供应商", null, 66L, false), "portal-user-9", 55L));
        assertEquals("门户不能为其他供应商提交准入申请", e.getMessage());
        verify(admissionMapper, never()).insert(any(ScmSupplierAdmission.class));
    }

    @Test
    void updateAllowedForDraftAndReturnedOnly()
    {
        ScmSupplierAdmission draft = draftAdmission(100L, "DRAFT", null);
        when(admissionMapper.selectByIdForUpdate(100L)).thenReturn(draft);
        when(admissionMapper.updateById(any(ScmSupplierAdmission.class))).thenReturn(1);

        AdmissionVO vo = service.update(100L,
                new AdmissionSaveRequest(null, "更名供应商", null, null, null, null, null, null, null, null,
                        null, null, null, null, "更新备注", List.of(new CategorySelection(11L, 1)),
                        List.of("wholesale"), List.of(77L)),
                99L);

        ArgumentCaptor<ScmSupplierAdmission> captor = ArgumentCaptor.forClass(ScmSupplierAdmission.class);
        verify(admissionMapper).updateById(captor.capture());
        ScmSupplierAdmission updated = captor.getValue();
        assertEquals("更名供应商", updated.getProposedSupplierName());
        assertEquals("更新备注", updated.getRemark());
        assertEquals("DRAFT", updated.getAdmissionStatus());
        assertEquals("SCM-AD-202612-000001", updated.getAdmissionCode());
        assertEquals("INTERNAL", updated.getApplicantType());
        assertEquals("99", updated.getApplicantId());
        assertNotNull(updated.getUpdatedAt());
        assertTrue(updated.getProposedSupplierData().contains("\"proposedSupplierName\":\"更名供应商\""));
        assertEquals("更名供应商", vo.proposedSupplierName());

        ScmSupplierAdmission underReview = draftAdmission(101L, "UNDER_REVIEW", null);
        when(admissionMapper.selectByIdForUpdate(101L)).thenReturn(underReview);
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.update(101L, saveRequest("新名称", null, null, false), 99L));
        assertEquals("当前状态不允许修改准入申请", e.getMessage());
    }

    @Test
    void updateReturnedKeepsReturnedStatus()
    {
        ScmSupplierAdmission returned = draftAdmission(100L, "RETURNED", null);
        when(admissionMapper.selectByIdForUpdate(100L)).thenReturn(returned);
        when(admissionMapper.updateById(any(ScmSupplierAdmission.class))).thenReturn(1);

        AdmissionVO vo = service.update(100L, saveRequest("补充资料", null, null, false), 99L);

        assertEquals("RETURNED", vo.admissionStatus());
    }

    @Test
    void submitMatchesActiveRuleAndFreezesSnapshot()
    {
        ScmSupplierAdmission admission = draftAdmission(100L, "DRAFT", proposedJson("测试供应商"));
        when(admissionMapper.selectByIdForUpdate(100L)).thenReturn(admission);
        when(ruleMapper.selectActiveRules()).thenReturn(List.of(rule(500L, "ADM_STD", 2, "ACTIVE",
                now.minusDays(1), now.plusDays(10), 2)));
        when(scopeMapper.selectByRuleId(500L)).thenReturn(List.of(
                scopeEntity(1L, 500L, "SUBJECT_NATURE", 11L, null, null, 0)));
        when(stepMapper.selectByRuleId(500L)).thenReturn(List.of(
                stepEntity(10L, 500L, 1, 201L, "supplier:admission:review", 1),
                stepEntity(11L, 500L, 2, 202L, "supplier:admission:approve", 1)));
        when(admissionMapper.updateById(any(ScmSupplierAdmission.class))).thenReturn(1);

        AdmissionVO vo = service.submit(100L, 99L);

        ArgumentCaptor<ScmSupplierAdmission> captor = ArgumentCaptor.forClass(ScmSupplierAdmission.class);
        verify(admissionMapper).updateById(captor.capture());
        ScmSupplierAdmission saved = captor.getValue();
        assertEquals("SUBMITTED", saved.getAdmissionStatus());
        assertEquals(500L, saved.getRuleId());
        assertEquals(2, saved.getRuleVersionNo());
        assertNotNull(saved.getSubmittedAt());
        assertNotNull(saved.getUpdatedAt());
        assertNotNull(saved.getRuleSnapshot());
        assertTrue(saved.getRuleSnapshot().contains("\"ruleCode\":\"ADM_STD\""));
        assertTrue(saved.getRuleSnapshot().contains("\"versionNo\":2"));
        assertTrue(saved.getRuleSnapshot().contains("\"permissionCode\":\"supplier:admission:review\""));
        assertTrue(saved.getRuleSnapshot().contains("\"permissionCode\":\"supplier:admission:approve\""));
        assertTrue(saved.getRuleSnapshot().contains("\"frozenAt\":"));
        assertEquals("SUBMITTED", vo.admissionStatus());
        assertEquals(500L, vo.ruleId());
    }

    @Test
    void submitRespectsRuleEffectiveWindowAndExclusion()
    {
        ScmSupplierAdmission admission = draftAdmission(100L, "DRAFT", proposedJson("测试供应商"));
        when(admissionMapper.selectByIdForUpdate(100L)).thenReturn(admission);

        when(ruleMapper.selectActiveRules()).thenReturn(List.of(
                rule(500L, "ADM_FUTURE", 1, "ACTIVE", now.plusHours(1), null, 1),
                rule(501L, "ADM_EXPIRED", 1, "ACTIVE", now.minusDays(2), now.minusMinutes(1), 1)));
        ServiceException none = assertThrows(ServiceException.class, () -> service.submit(100L, 99L));
        assertEquals("未匹配到有效供应商准入规则，无法提交", none.getMessage());

        when(ruleMapper.selectActiveRules()).thenReturn(List.of(
                rule(502L, "ADM_EXCLUDED", 1, "ACTIVE", now.minusDays(1), null, 1)));
        when(scopeMapper.selectByRuleId(502L)).thenReturn(List.of(
                scopeEntity(1L, 502L, "SUBJECT_NATURE", 11L, null, null, 0),
                scopeEntity(2L, 502L, "SUBJECT_NATURE", 11L, null, null, 1)));
        ServiceException excluded = assertThrows(ServiceException.class, () -> service.submit(100L, 99L));
        assertEquals("未匹配到有效供应商准入规则，无法提交", excluded.getMessage());
        verify(admissionMapper, never()).updateById(any(ScmSupplierAdmission.class));
    }

    @Test
    void submitRejectsMultipleMatchingActiveRules()
    {
        ScmSupplierAdmission admission = draftAdmission(100L, "DRAFT", proposedJson("测试供应商"));
        when(admissionMapper.selectByIdForUpdate(100L)).thenReturn(admission);
        when(ruleMapper.selectActiveRules()).thenReturn(List.of(
                rule(500L, "ADM_A", 1, "ACTIVE", now.minusDays(1), null, 1),
                rule(501L, "ADM_B", 1, "ACTIVE", now.minusDays(1), null, 1)));
        when(scopeMapper.selectByRuleId(500L)).thenReturn(List.of(
                scopeEntity(1L, 500L, "SUBJECT_NATURE", 11L, null, null, 0)));
        when(scopeMapper.selectByRuleId(501L)).thenReturn(List.of(
                scopeEntity(2L, 501L, "SUBJECT_NATURE", 11L, null, null, 0)));

        ServiceException e = assertThrows(ServiceException.class, () -> service.submit(100L, 99L));
        assertEquals("存在多个匹配的有效准入规则，请联系管理员配置唯一规则", e.getMessage());
        verify(admissionMapper, never()).updateById(any(ScmSupplierAdmission.class));
    }

    @Test
    void resubmitAfterReturnKeepsFrozenRuleSnapshotAndDoesNotRematch()
    {
        String snapshot = ruleSnapshotJson(2);
        ScmSupplierAdmission admission = draftAdmission(100L, "RETURNED", proposedJson("测试供应商"));
        admission.setRuleId(500L);
        admission.setRuleVersionNo(2);
        admission.setRuleSnapshot(snapshot);
        admission.setSubmittedAt(now.minusDays(1));
        when(admissionMapper.selectByIdForUpdate(100L)).thenReturn(admission);
        when(admissionMapper.updateById(any(ScmSupplierAdmission.class))).thenReturn(1);

        AdmissionVO vo = service.submit(100L, 99L);

        assertEquals("SUBMITTED", vo.admissionStatus());
        assertEquals(500L, admission.getRuleId());
        assertEquals(2, admission.getRuleVersionNo());
        assertEquals(snapshot, admission.getRuleSnapshot());
        assertNotNull(admission.getSubmittedAt());
        verify(ruleMapper, never()).selectActiveRules();
    }

    @Test
    void submitRejectsInvalidStatusAndDuplicateSupplierAdmission()
    {
        ScmSupplierAdmission approved = draftAdmission(100L, "APPROVED", proposedJson("测试供应商"));
        when(admissionMapper.selectByIdForUpdate(100L)).thenReturn(approved);
        assertEquals("当前状态不允许提交准入申请",
                assertThrows(ServiceException.class, () -> service.submit(100L, 99L)).getMessage());

        ScmSupplierAdmission existingSupplier = draftAdmission(101L, "DRAFT", proposedJson("测试供应商"));
        existingSupplier.setSupplierId(55L);
        when(admissionMapper.selectByIdForUpdate(101L)).thenReturn(existingSupplier);
        when(admissionMapper.countActiveBySupplierId(eq(55L), anyCollection(), eq(101L))).thenReturn(1L);
        ServiceException duplicate = assertThrows(ServiceException.class, () -> service.submit(101L, 99L));
        assertEquals("该供应商已存在未完成的准入申请，请勿重复提交", duplicate.getMessage());
    }

    @Test
    void reviewStepOneApprovalMovesToUnderReviewAndAppendsRoundOneRecord()
    {
        ScmSupplierAdmission admission = submittedAdmission(100L, 2);
        when(admissionMapper.selectByIdForUpdate(100L)).thenReturn(admission);
        when(reviewMapper.selectMaxRound(100L)).thenReturn(null);
        when(reviewMapper.selectByRound(100L, 1)).thenReturn(List.of());
        when(reviewMapper.insert(any(ScmSupplierAdmissionReview.class))).thenReturn(1);
        when(admissionMapper.updateById(any(ScmSupplierAdmission.class))).thenReturn(1);

        AdmissionVO vo = service.review(100L, new ReviewRequest(1, " approved ", " 资料齐全 ", null),
                88L, Set.of("supplier:admission:review"));

        ArgumentCaptor<ScmSupplierAdmissionReview> reviewCaptor =
                ArgumentCaptor.forClass(ScmSupplierAdmissionReview.class);
        verify(reviewMapper).insert(reviewCaptor.capture());
        ScmSupplierAdmissionReview review = reviewCaptor.getValue();
        assertNotNull(review.getId());
        assertEquals(100L, review.getAdmissionId());
        assertEquals(1, review.getStepNo());
        assertEquals(1, review.getReviewRound());
        assertEquals(88L, review.getReviewerId());
        assertEquals("APPROVED", review.getReviewResult());
        assertEquals("资料齐全", review.getReviewComment());
        assertNotNull(review.getReviewedAt());
        assertNotNull(review.getCreatedAt());

        ArgumentCaptor<ScmSupplierAdmission> admissionCaptor =
                ArgumentCaptor.forClass(ScmSupplierAdmission.class);
        verify(admissionMapper).updateById(admissionCaptor.capture());
        assertEquals("UNDER_REVIEW", admissionCaptor.getValue().getAdmissionStatus());
        assertNull(admissionCaptor.getValue().getAdmissionResultAt());
        assertEquals("UNDER_REVIEW", vo.admissionStatus());
        verify(masterService, never()).createApproved(any(), anyLong());
    }

    @Test
    void reviewFinalApprovalCreatesApprovedSupplierAndLinksResult()
    {
        ScmSupplierAdmission admission = submittedAdmission(100L, 2);
        admission.setAdmissionStatus("UNDER_REVIEW");
        admission.setProposedSupplierData(proposedJsonWithEncrypted("测试供应商"));
        when(admissionMapper.selectByIdForUpdate(100L)).thenReturn(admission);
        when(reviewMapper.selectMaxRound(100L)).thenReturn(1);
        ScmSupplierAdmissionReview stepOne = reviewEntity(100L, 1, 1, "APPROVED");
        when(reviewMapper.selectByRound(100L, 1)).thenReturn(List.of(stepOne));
        when(registrationCipher.decrypt("ENC")).thenReturn("9131-0000X");
        SupplierVO created = supplierVO(777L, 888L);
        when(masterService.createApproved(any(ScmSupplierMasterDtos.SaveRequest.class), eq(88L))).thenReturn(created);
        when(reviewMapper.insert(any(ScmSupplierAdmissionReview.class))).thenReturn(1);
        when(admissionMapper.updateById(any(ScmSupplierAdmission.class))).thenReturn(1);

        AdmissionVO vo = service.review(100L, new ReviewRequest(2, "APPROVED", "同意准入", 1),
                88L, Set.of("supplier:admission:approve"));

        ArgumentCaptor<ScmSupplierMasterDtos.SaveRequest> requestCaptor =
                ArgumentCaptor.forClass(ScmSupplierMasterDtos.SaveRequest.class);
        verify(masterService).createApproved(requestCaptor.capture(), eq(88L));
        ScmSupplierMasterDtos.SaveRequest masterRequest = requestCaptor.getValue();
        assertEquals("测试供应商", masterRequest.supplierName());
        assertEquals("9131-0000X", masterRequest.registrationNo());
        assertEquals("CN", masterRequest.registrationCountryCode());
        assertEquals("USCC", masterRequest.registrationType());
        assertEquals("张三", masterRequest.legalRepresentative());
        assertEquals(2, masterRequest.categories().size());
        assertEquals(11L, masterRequest.categories().get(0).categoryId());
        assertEquals(1, masterRequest.categories().get(0).isPrimary());
        assertEquals(12L, masterRequest.categories().get(1).categoryId());
        assertEquals(0, masterRequest.categories().get(1).isPrimary());
        assertEquals("准入申请通过：SCM-AD-202612-000001", masterRequest.changeReason());
        verify(registrationCipher).decrypt("ENC");

        ArgumentCaptor<ScmSupplierAdmission> admissionCaptor =
                ArgumentCaptor.forClass(ScmSupplierAdmission.class);
        verify(admissionMapper).updateById(admissionCaptor.capture());
        ScmSupplierAdmission saved = admissionCaptor.getValue();
        assertEquals("APPROVED", saved.getAdmissionStatus());
        assertEquals(777L, saved.getSupplierId());
        assertEquals(777L, saved.getCreatedSupplierId());
        assertEquals(888L, saved.getCreatedProfileVersionId());
        assertNotNull(saved.getAdmissionResultAt());
        assertNotNull(saved.getUpdatedAt());
        assertEquals("APPROVED", vo.admissionStatus());
        assertEquals(777L, vo.createdSupplierId());
        assertEquals(888L, vo.createdProfileVersionId());

        ArgumentCaptor<ScmSupplierAdmissionReview> reviewCaptor =
                ArgumentCaptor.forClass(ScmSupplierAdmissionReview.class);
        verify(reviewMapper).insert(reviewCaptor.capture());
        assertEquals(2, reviewCaptor.getValue().getStepNo());
        assertEquals(1, reviewCaptor.getValue().getReviewRound());
        assertEquals("APPROVED", reviewCaptor.getValue().getReviewResult());
    }

    @Test
    void reviewFinalApprovalOfExistingSupplierLinksWithoutCreatingNewSupplier()
    {
        ScmSupplierAdmission admission = submittedAdmission(100L, 1);
        admission.setSupplierId(55L);
        when(admissionMapper.selectByIdForUpdate(100L)).thenReturn(admission);
        when(reviewMapper.selectMaxRound(100L)).thenReturn(null);
        when(reviewMapper.selectByRound(100L, 1)).thenReturn(List.of());
        when(supplierMapper.selectById(55L)).thenReturn(supplier(55L));
        when(reviewMapper.insert(any(ScmSupplierAdmissionReview.class))).thenReturn(1);
        when(admissionMapper.updateById(any(ScmSupplierAdmission.class))).thenReturn(1);

        AdmissionVO vo = service.review(100L, new ReviewRequest(1, "APPROVED", "同意", null),
                88L, Set.of("supplier:admission:review"));

        assertEquals("APPROVED", vo.admissionStatus());
        assertEquals(55L, vo.supplierId());
        assertNull(vo.createdSupplierId());
        assertNull(vo.createdProfileVersionId());
        verify(masterService, never()).createApproved(any(), anyLong());
    }

    @Test
    void reviewReturnThenResubmitStartsNextReviewRound()
    {
        ScmSupplierAdmission submitted = submittedAdmission(100L, 2);
        when(admissionMapper.selectByIdForUpdate(100L)).thenReturn(submitted);
        when(reviewMapper.selectMaxRound(100L)).thenReturn(null);
        when(reviewMapper.selectByRound(100L, 1)).thenReturn(List.of());
        when(reviewMapper.insert(any(ScmSupplierAdmissionReview.class))).thenReturn(1);
        when(admissionMapper.updateById(any(ScmSupplierAdmission.class))).thenReturn(1);

        AdmissionVO returned = service.review(100L, new ReviewRequest(1, "RETURNED", "补充注册地址", null),
                88L, Set.of("supplier:admission:review"));
        assertEquals("RETURNED", returned.admissionStatus());
        assertEquals("RETURNED", submitted.getAdmissionStatus());

        when(admissionMapper.selectByIdForUpdate(100L)).thenReturn(submitted);
        AdmissionVO resubmitted = service.submit(100L, 99L);
        assertEquals("SUBMITTED", resubmitted.admissionStatus());

        when(reviewMapper.selectMaxRound(100L)).thenReturn(1);
        when(reviewMapper.selectByRound(100L, 2)).thenReturn(List.of());
        AdmissionVO roundTwo = service.review(100L, new ReviewRequest(1, "APPROVED", "已补充", 2),
                88L, Set.of("supplier:admission:review"));

        assertEquals("UNDER_REVIEW", roundTwo.admissionStatus());
        List<ScmSupplierAdmissionReview> inserted = new ArrayList<>();
        ArgumentCaptor<ScmSupplierAdmissionReview> captor =
                ArgumentCaptor.forClass(ScmSupplierAdmissionReview.class);
        verify(reviewMapper, org.mockito.Mockito.times(2)).insert(captor.capture());
        inserted.addAll(captor.getAllValues());
        assertEquals(1, inserted.get(0).getReviewRound());
        assertEquals("RETURNED", inserted.get(0).getReviewResult());
        assertEquals(2, inserted.get(1).getReviewRound());
        assertEquals("APPROVED", inserted.get(1).getReviewResult());
    }

    @Test
    void reviewRejectFinalStepSetsRejectedWithoutSupplierCreation()
    {
        ScmSupplierAdmission admission = submittedAdmission(100L, 1);
        when(admissionMapper.selectByIdForUpdate(100L)).thenReturn(admission);
        when(reviewMapper.selectMaxRound(100L)).thenReturn(null);
        when(reviewMapper.selectByRound(100L, 1)).thenReturn(List.of());
        when(reviewMapper.insert(any(ScmSupplierAdmissionReview.class))).thenReturn(1);
        when(admissionMapper.updateById(any(ScmSupplierAdmission.class))).thenReturn(1);

        AdmissionVO vo = service.review(100L, new ReviewRequest(1, "REJECTED", "资质不符", null),
                88L, Set.of("supplier:admission:review"));

        assertEquals("REJECTED", vo.admissionStatus());
        assertNotNull(vo.admissionResultAt());
        assertNull(vo.createdSupplierId());
        assertEquals("REJECTED", admission.getAdmissionStatus());
        verify(masterService, never()).createApproved(any(), anyLong());
    }

    @Test
    void reviewValidatesStepRoundResultPermissionAndDuplicateSubmission()
    {
        ScmSupplierAdmission admission = submittedAdmission(100L, 2);
        when(admissionMapper.selectByIdForUpdate(100L)).thenReturn(admission);
        when(reviewMapper.selectMaxRound(100L)).thenReturn(null);
        when(reviewMapper.selectByRound(100L, 1)).thenReturn(List.of());

        ServiceException wrongStep = assertThrows(ServiceException.class, () -> service.review(100L,
                new ReviewRequest(2, "APPROVED", null, null), 88L, Set.of("supplier:admission:review")));
        assertEquals("当前审核环节为第1级，请刷新后重试", wrongStep.getMessage());
        assertEquals(HttpStatus.CONFLICT, wrongStep.getCode());

        ServiceException staleRound = assertThrows(ServiceException.class, () -> service.review(100L,
                new ReviewRequest(1, "APPROVED", null, 0), 88L, Set.of("supplier:admission:review")));
        assertEquals("审核轮次已变化，请刷新后重试", staleRound.getMessage());
        assertEquals(HttpStatus.CONFLICT, staleRound.getCode());

        ServiceException forbidden = assertThrows(ServiceException.class, () -> service.review(100L,
                new ReviewRequest(1, "APPROVED", null, null), 88L, Set.of("other:perm")));
        assertEquals("当前用户无权审核该环节", forbidden.getMessage());
        assertEquals(HttpStatus.FORBIDDEN, forbidden.getCode());

        ServiceException invalidResult = assertThrows(ServiceException.class, () -> service.review(100L,
                new ReviewRequest(1, "WITHDRAWN", null, null), 88L, Set.of("supplier:admission:review")));
        assertEquals("审核结果取值不合法：WITHDRAWN", invalidResult.getMessage());

        when(reviewMapper.insert(any(ScmSupplierAdmissionReview.class))).thenThrow(new DuplicateKeyException("dup"));
        ServiceException duplicate = assertThrows(ServiceException.class, () -> service.review(100L,
                new ReviewRequest(1, "APPROVED", null, null), 88L, Set.of("supplier:admission:review")));
        assertEquals("该审核环节已处理，请刷新后重试", duplicate.getMessage());
        assertEquals(HttpStatus.CONFLICT, duplicate.getCode());
        verify(admissionMapper, never()).updateById(any(ScmSupplierAdmission.class));
        verify(masterService, never()).createApproved(any(), anyLong());
    }

    @Test
    void reviewRejectsMissingReviewerOrInvalidStatus()
    {
        ScmSupplierAdmission draft = draftAdmission(100L, "DRAFT", proposedJson("测试供应商"));
        when(admissionMapper.selectByIdForUpdate(100L)).thenReturn(draft);
        assertEquals("审核人不能为空",
                assertThrows(ServiceException.class, () -> service.review(100L,
                        new ReviewRequest(1, "APPROVED", null, null), null,
                        Set.of("supplier:admission:review"))).getMessage());
        assertEquals("当前准入申请状态不允许审核：DRAFT",
                assertThrows(ServiceException.class, () -> service.review(100L,
                        new ReviewRequest(1, "APPROVED", null, null), 88L,
                        Set.of("supplier:admission:review"))).getMessage());
    }

    @Test
    void withdrawAndCancelAppendReviewRecordsAndStopFurtherActions()
    {
        ScmSupplierAdmission submitted = submittedAdmission(100L, 2);
        when(admissionMapper.selectByIdForUpdate(100L)).thenReturn(submitted);
        when(reviewMapper.selectMaxRound(100L)).thenReturn(null);
        when(reviewMapper.insert(any(ScmSupplierAdmissionReview.class))).thenReturn(1);
        when(admissionMapper.updateById(any(ScmSupplierAdmission.class))).thenReturn(1);

        AdmissionVO withdrawn = service.withdraw(100L, new AdmissionActionRequest(" 不再申请 "), 99L);
        assertEquals("WITHDRAWN", withdrawn.admissionStatus());
        ArgumentCaptor<ScmSupplierAdmissionReview> reviewCaptor =
                ArgumentCaptor.forClass(ScmSupplierAdmissionReview.class);
        verify(reviewMapper).insert(reviewCaptor.capture());
        assertEquals(0, reviewCaptor.getValue().getStepNo());
        assertEquals(0, reviewCaptor.getValue().getReviewRound());
        assertEquals("WITHDRAWN", reviewCaptor.getValue().getReviewResult());
        assertEquals("不再申请", reviewCaptor.getValue().getReviewComment());
        assertEquals(99L, reviewCaptor.getValue().getReviewerId());

        ServiceException invalidWithdraw = assertThrows(ServiceException.class,
                () -> service.withdraw(100L, null, 99L));
        assertEquals("当前状态不允许撤回准入申请", invalidWithdraw.getMessage());

        ScmSupplierAdmission draft = draftAdmission(101L, "DRAFT", proposedJson("草稿供应商"));
        when(admissionMapper.selectByIdForUpdate(101L)).thenReturn(draft);
        when(reviewMapper.selectMaxRound(101L)).thenReturn(null);
        AdmissionVO cancelled = service.cancel(101L, new AdmissionActionRequest("取消草稿"), 99L);
        assertEquals("CANCELLED", cancelled.admissionStatus());

        assertEquals("当前状态不允许取消准入申请",
                assertThrows(ServiceException.class, () -> service.cancel(100L, null, 99L)).getMessage());
    }

    @Test
    void stateMachineRejectsTransitionOutsideGraphBeforeAnyWrite()
    {
        ScmSupplierAdmission draft = draftAdmission(100L, "DRAFT", proposedJson("草稿供应商"));
        when(admissionMapper.selectByIdForUpdate(100L)).thenReturn(draft);
        when(reviewMapper.selectMaxRound(100L)).thenReturn(null);

        ServiceException rejected = assertThrows(ServiceException.class,
                () -> invokeAction(100L, Set.of("DRAFT"), "当前状态不允许操作", "APPROVED", "APPROVED"));
        assertEquals("当前状态不允许操作", rejected.getMessage());
        verify(reviewMapper, never()).insert(any(ScmSupplierAdmissionReview.class));
        verify(admissionMapper, never()).updateById(any(ScmSupplierAdmission.class));

        assertTrue(ScmSupplierAdmissionConstants.canTransition("DRAFT", "SUBMITTED"));
        assertTrue(ScmSupplierAdmissionConstants.canTransition("DRAFT", "CANCELLED"));
        assertFalse(ScmSupplierAdmissionConstants.canTransition("DRAFT", "APPROVED"));
        assertFalse(ScmSupplierAdmissionConstants.canTransition("APPROVED", "DRAFT"));
    }

    @Test
    void actionAllowsTransitionInsideGraphAndPersistsReview()
    {
        ScmSupplierAdmission draft = draftAdmission(101L, "DRAFT", proposedJson("草稿供应商"));
        when(admissionMapper.selectByIdForUpdate(101L)).thenReturn(draft);
        when(reviewMapper.selectMaxRound(101L)).thenReturn(null);
        when(reviewMapper.insert(any(ScmSupplierAdmissionReview.class))).thenReturn(1);
        when(admissionMapper.updateById(any(ScmSupplierAdmission.class))).thenReturn(1);

        AdmissionVO cancelled = invokeAction(101L, Set.of("DRAFT"), "当前状态不允许操作",
                "CANCELLED", "CANCELLED");

        assertEquals("CANCELLED", cancelled.admissionStatus());
        verify(reviewMapper).insert(any(ScmSupplierAdmissionReview.class));
        verify(admissionMapper).updateById(draft);
    }

    private AdmissionVO invokeAction(Long admissionId, Set<String> allowedStatuses, String invalidStatusMessage,
            String targetStatus, String reviewResult)
    {
        try
        {
            Method method = ScmSupplierAdmissionServiceImpl.class.getDeclaredMethod("action",
                    Long.class, AdmissionActionRequest.class, Long.class, Set.class, String.class,
                    String.class, String.class);
            method.setAccessible(true);
            return (AdmissionVO) method.invoke(service, admissionId, new AdmissionActionRequest("理由"), 99L,
                    allowedStatuses, invalidStatusMessage, targetStatus, reviewResult);
        }
        catch (InvocationTargetException e)
        {
            if (e.getCause() instanceof RuntimeException runtime)
            {
                throw runtime;
            }
            throw new IllegalStateException(e.getCause());
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void pageDetailAndReviewsMapRecords()
    {
        ScmSupplierAdmission entity = draftAdmission(100L, "DRAFT", proposedJson("测试供应商"));
        entity.setProposedSupplierData(proposedJsonWithEncrypted("测试供应商"));
        Page<ScmSupplierAdmission> pageResult = new Page<>(1, 10, 1);
        pageResult.setRecords(List.of(entity));
        when(admissionMapper.selectPage(any(), any())).thenReturn(pageResult);
        AdmissionQuery query = new AdmissionQuery();
        query.setKeyword(" 测试 ");
        query.setAdmissionStatus("draft");
        query.setApplicantType("internal");

        var page = service.page(new Page<>(1, 10), query);

        assertEquals(1, page.getTotal());
        assertEquals("测试供应商", page.getRecords().get(0).proposedSupplierName());
        assertFalse(page.getRecords().get(0).proposedSupplierData().contains("ENC"));

        when(admissionMapper.selectById(100L)).thenReturn(entity);
        AdmissionVO detail = service.detail(100L);
        assertEquals("SCM-AD-202612-000001", detail.admissionCode());
        assertTrue(detail.hasRegistrationNo());

        when(admissionMapper.selectById(999L)).thenReturn(null);
        ServiceException missing = assertThrows(ServiceException.class, () -> service.detail(999L));
        assertEquals(HttpStatus.NOT_FOUND, missing.getCode());

        ScmSupplierAdmissionReview review = reviewEntity(100L, 1, 1, "RETURNED");
        when(reviewMapper.selectByAdmissionId(100L)).thenReturn(List.of(review));
        assertEquals(1, service.listReviews(100L).size());

        query.setAdmissionStatus("BAD");
        assertThrows(ServiceException.class, () -> service.page(new Page<>(1, 10), query));
    }

    private AdmissionSaveRequest saveRequest(String name, String registrationNo, Long supplierId, boolean withRegistration)
    {
        return new AdmissionSaveRequest(
                supplierId,
                name,
                withRegistration ? "Test Supplier Co., Ltd" : null,
                withRegistration ? "测试简称" : null,
                withRegistration ? "cn" : null,
                withRegistration ? "uscc" : null,
                registrationNo,
                withRegistration ? "张三" : null,
                withRegistration ? "上海市浦东新区" : null,
                withRegistration ? "上海市徐汇区" : null,
                null,
                null,
                null,
                withRegistration ? "一般经营项目" : null,
                "备注",
                List.of(new CategorySelection(11L, 1), new CategorySelection(12L, 0)),
                List.of(" wholesale "),
                List.of(77L));
    }

    private ScmSupplierAdmission draftAdmission(Long id, String status, String proposedData)
    {
        ScmSupplierAdmission admission = new ScmSupplierAdmission();
        admission.setId(id);
        admission.setAdmissionCode("SCM-AD-202612-000001");
        admission.setApplicantType("INTERNAL");
        admission.setApplicantId("99");
        admission.setProposedSupplierName("测试供应商");
        admission.setProposedSupplierData(proposedData);
        admission.setAdmissionStatus(status);
        admission.setRemark("备注");
        admission.setCreatedAt(now.minusDays(1));
        admission.setUpdatedAt(now.minusDays(1));
        return admission;
    }

    private ScmSupplierAdmission submittedAdmission(Long id, int maxReviewLevel)
    {
        ScmSupplierAdmission admission = draftAdmission(id, "SUBMITTED", proposedJson("测试供应商"));
        admission.setRuleId(500L);
        admission.setRuleVersionNo(2);
        admission.setRuleSnapshot(ruleSnapshotJson(maxReviewLevel));
        admission.setSubmittedAt(now.minusHours(1));
        return admission;
    }

    private ScmSupplierAdmissionReview reviewEntity(Long admissionId, int stepNo, int round, String result)
    {
        ScmSupplierAdmissionReview review = new ScmSupplierAdmissionReview();
        review.setId(1000L + stepNo + round);
        review.setAdmissionId(admissionId);
        review.setStepNo(stepNo);
        review.setReviewRound(round);
        review.setReviewerId(88L);
        review.setReviewResult(result);
        review.setReviewedAt(now.minusMinutes(10));
        review.setCreatedAt(now.minusMinutes(10));
        return review;
    }

    private String proposedJson(String name)
    {
        return ScmSnapshotSupport.build(proposedMap(name, null, null)).json();
    }

    private String proposedJsonWithEncrypted(String name)
    {
        return ScmSnapshotSupport.build(proposedMap(name, "ENC", "HASH")).json();
    }

    private Map<String, Object> proposedMap(String name, String encrypted, String hash)
    {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("schemaVersion", 1);
        map.put("proposedSupplierName", name);
        map.put("supplierNameEn", "Test Supplier Co., Ltd");
        map.put("supplierShortName", "测试简称");
        map.put("registrationCountryCode", "CN");
        map.put("registrationType", "USCC");
        map.put("registrationNoEncrypted", encrypted);
        map.put("registrationNoHash", hash);
        map.put("legalRepresentative", "张三");
        map.put("registeredAddress", "上海市浦东新区");
        map.put("businessAddress", "上海市徐汇区");
        map.put("establishmentDate", null);
        map.put("registeredCapital", null);
        map.put("registeredCapitalCurrency", null);
        map.put("businessScope", "一般经营项目");
        map.put("categories", List.of(
                Map.of("categoryId", 11L, "categoryDimension", "SUBJECT_NATURE",
                        "categoryCode", "C11", "categoryName", "主体性质A", "isPrimary", 1),
                Map.of("categoryId", 12L, "categoryDimension", "BUSINESS_SCOPE",
                        "categoryCode", "C12", "categoryName", "经营品类A", "isPrimary", 0)));
        map.put("businessScopeCodes", List.of("WHOLESALE"));
        map.put("materialCategoryIds", List.of(77L));
        return map;
    }

    private String ruleSnapshotJson(int maxReviewLevel)
    {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("schemaVersion", 1);
        map.put("ruleId", 500L);
        map.put("ruleCode", "ADM_STD");
        map.put("ruleName", "标准准入规则");
        map.put("versionNo", 2);
        map.put("maxReviewLevel", maxReviewLevel);
        map.put("effectiveAt", "2026-12-01 00:00:00");
        map.put("expireAt", null);
        map.put("scopes", List.of(
                Map.of("id", 1L, "categoryDimension", "SUBJECT_NATURE", "categoryId", 11L,
                        "isExclude", 0)));
        List<Map<String, Object>> steps = new ArrayList<>();
        steps.add(Map.of("id", 10L, "stepNo", 1, "departmentId", 201L,
                "permissionCode", "supplier:admission:review", "requiredFlag", 1));
        if (maxReviewLevel >= 2)
        {
            steps.add(Map.of("id", 11L, "stepNo", 2, "departmentId", 202L,
                    "permissionCode", "supplier:admission:approve", "requiredFlag", 1));
        }
        map.put("steps", steps);
        map.put("frozenAt", now.minusHours(1).format(
                java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        return ScmSnapshotSupport.build(map).json();
    }

    private ScmSupplierAdmissionRule rule(Long id, String code, int versionNo, String status,
            LocalDateTime effectiveAt, LocalDateTime expireAt, int maxReviewLevel)
    {
        ScmSupplierAdmissionRule rule = new ScmSupplierAdmissionRule();
        rule.setId(id);
        rule.setRuleCode(code);
        rule.setRuleName("规则" + code);
        rule.setVersionNo(versionNo);
        rule.setRuleStatus(status);
        rule.setEffectiveAt(effectiveAt);
        rule.setExpireAt(expireAt);
        rule.setMaxReviewLevel(maxReviewLevel);
        rule.setCreatedAt(now.minusDays(1));
        return rule;
    }

    private ScmSupplierAdmissionRuleScope scopeEntity(Long id, Long ruleId, String dimension, Long categoryId,
            String businessScopeCode, Long materialCategoryId, int isExclude)
    {
        ScmSupplierAdmissionRuleScope scope = new ScmSupplierAdmissionRuleScope();
        scope.setId(id);
        scope.setRuleId(ruleId);
        scope.setCategoryDimension(dimension);
        scope.setCategoryId(categoryId);
        scope.setBusinessScopeCode(businessScopeCode);
        scope.setMaterialCategoryId(materialCategoryId);
        scope.setIsExclude(isExclude);
        scope.setCreatedAt(now);
        return scope;
    }

    private ScmSupplierAdmissionRuleStep stepEntity(Long id, Long ruleId, int stepNo, Long departmentId,
            String permissionCode, int requiredFlag)
    {
        ScmSupplierAdmissionRuleStep step = new ScmSupplierAdmissionRuleStep();
        step.setId(id);
        step.setRuleId(ruleId);
        step.setStepNo(stepNo);
        step.setDepartmentId(departmentId);
        step.setPermissionCode(permissionCode);
        step.setRequiredFlag(requiredFlag);
        step.setCreatedAt(now);
        return step;
    }

    private ScmSupplierCategory category(Long id, String name, String dimension, String status)
    {
        ScmSupplierCategory category = new ScmSupplierCategory();
        category.setId(id);
        category.setCategoryCode("C" + id);
        category.setCategoryName(name);
        category.setCategoryDimension(dimension);
        category.setStatus(status);
        return category;
    }

    private ScmSupplier supplier(Long id)
    {
        ScmSupplier supplier = new ScmSupplier();
        supplier.setId(id);
        supplier.setSupplierName("已有供应商" + id);
        supplier.setSupplierCode("SCM-SUP-000001");
        return supplier;
    }

    private SupplierVO supplierVO(Long id, Long profileVersionId)
    {
        return new SupplierVO(id, "SCM-SUP-000001", "测试供应商", null, null, null, null, true,
                null, null, null, null, null, null, null, "APPROVED", "NOT_STARTED", "LOW",
                "NORMAL", null, null, profileVersionId, 1, "APPROVED", null, 88L, now, 88L, now);
    }
}
