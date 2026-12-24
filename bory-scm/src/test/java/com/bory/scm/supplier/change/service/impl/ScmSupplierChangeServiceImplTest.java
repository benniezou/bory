package com.bory.scm.supplier.change.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.change.domain.ScmSupplierChange;
import com.bory.scm.supplier.change.domain.ScmSupplierChangeItem;
import com.bory.scm.supplier.change.domain.ScmSupplierChangeReview;
import com.bory.scm.supplier.change.dto.ScmSupplierChangeDtos;
import com.bory.scm.supplier.change.mapper.ScmSupplierChangeItemMapper;
import com.bory.scm.supplier.change.mapper.ScmSupplierChangeMapper;
import com.bory.scm.supplier.change.mapper.ScmSupplierChangeReviewMapper;
import com.bory.scm.supplier.change.vo.ScmSupplierChangeVOs.ChangeVO;
import com.bory.scm.supplier.master.domain.ScmSupplier;
import com.bory.scm.supplier.master.dto.ScmSupplierMasterDtos;
import com.bory.scm.supplier.master.mapper.ScmSupplierMapper;
import com.bory.scm.supplier.master.service.IScmSupplierMasterService;
import com.bory.scm.supplier.master.support.ScmNumberService;
import com.bory.scm.supplier.master.vo.ScmSupplierVOs.SupplierVO;

class ScmSupplierChangeServiceImplTest
{
    private ScmSupplierChangeMapper changeMapper;
    private ScmSupplierChangeItemMapper itemMapper;
    private ScmSupplierChangeReviewMapper reviewMapper;
    private ScmSupplierMapper supplierMapper;
    private IScmSupplierMasterService masterService;
    private ScmNumberService numberService;
    private ScmSupplierChangeServiceImpl service;

    @BeforeEach
    void setUp()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, ScmSupplierChange.class);
        TableInfoHelper.initTableInfo(assistant, ScmSupplierChangeItem.class);
        TableInfoHelper.initTableInfo(assistant, ScmSupplierChangeReview.class);
        changeMapper = mock(ScmSupplierChangeMapper.class);
        itemMapper = mock(ScmSupplierChangeItemMapper.class);
        reviewMapper = mock(ScmSupplierChangeReviewMapper.class);
        supplierMapper = mock(ScmSupplierMapper.class);
        masterService = mock(IScmSupplierMasterService.class);
        numberService = mock(ScmNumberService.class);
        when(numberService.next(eq("SCM_SUPPLIER_CHANGE"), anyLong())).thenReturn("SCM-CHG-202612-000001");
        service = new ScmSupplierChangeServiceImpl(changeMapper, itemMapper, reviewMapper, supplierMapper,
                masterService, numberService);
    }

    @Test
    void createNormalDraftCapturesBaseVersionAndNormalizesItems()
    {
        ScmSupplier supplier = supplier(10L, 3);
        when(supplierMapper.selectByIdForUpdate(10L)).thenReturn(supplier);
        List<ScmSupplierChange> changes = new ArrayList<>();
        when(changeMapper.insert(any(ScmSupplierChange.class))).thenAnswer(inv -> {
            changes.add(inv.getArgument(0));
            return 1;
        });
        List<ScmSupplierChangeItem> items = new ArrayList<>();
        when(itemMapper.insert(any(ScmSupplierChangeItem.class))).thenAnswer(inv -> {
            items.add(inv.getArgument(0));
            return 1;
        });

        ChangeVO vo = service.create(saveRequest(10L, "NORMAL", "更新经营地址",
                List.of(new ScmSupplierChangeDtos.ChangeItemInput("supplier.businessAddress",
                        "\"旧经营地址\"", "新经营地址", "NORMAL"))), 99L);

        ScmSupplierChange change = changes.get(0);
        assertNotNull(change.getId());
        assertEquals("SCM-CHG-202612-000001", change.getChangeCode());
        assertEquals(10L, change.getSupplierId());
        assertEquals("NORMAL", change.getChangeType());
        assertEquals("DRAFT", change.getChangeStatus());
        assertEquals(3, change.getBaseProfileVersion());
        assertEquals("更新经营地址", change.getChangeReason());
        assertEquals(99L, change.getApplicantId());
        assertNotNull(change.getCreatedAt());
        assertNull(change.getSubmittedAt());
        verify(numberService).next("SCM_SUPPLIER_CHANGE", change.getId());
        assertEquals(vo.id(), change.getId());
        assertEquals("DRAFT", vo.changeStatus());
        assertEquals(1, items.size());
        ScmSupplierChangeItem item = items.get(0);
        assertEquals("businessAddress", item.getFieldPath());
        assertEquals("\"旧经营地址\"", item.getOldValue());
        assertEquals("\"新经营地址\"", item.getNewValue());
        assertEquals("NORMAL", item.getChangeCategory());
        assertEquals(change.getId(), item.getChangeId());
        assertNotNull(item.getCreatedAt());
    }

    @Test
    void createRejectsMissingSupplier()
    {
        when(supplierMapper.selectByIdForUpdate(10L)).thenReturn(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(saveRequest(10L, "NORMAL", "原因",
                        List.of(item("remark", "\"a\"", "\"b\"", "NORMAL"))), 99L));
        assertEquals("供应商不存在或已清理", ex.getMessage());
        verify(changeMapper, never()).insert(any(ScmSupplierChange.class));
    }

    @Test
    void createImportantRequiresReason()
    {
        when(supplierMapper.selectByIdForUpdate(10L)).thenReturn(supplier(10L, 1));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(saveRequest(10L, "IMPORTANT", "  ",
                        List.of(item("legalRepresentative", "\"a\"", "\"b\"", "IMPORTANT"))), 99L));
        assertEquals("变更原因不能为空", ex.getMessage());
    }

    @Test
    void createRejectsSensitiveFieldPath()
    {
        when(supplierMapper.selectByIdForUpdate(10L)).thenReturn(supplier(10L, 1));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(saveRequest(10L, "HIGH_RISK", "账户变更",
                        List.of(item("bankAccountNo", "\"6222\"", "\"6223\"", "HIGH_RISK"))), 99L));
        assertTrue(ex.getMessage().contains("敏感"));
        verify(changeMapper, never()).insert(any(ScmSupplierChange.class));
    }

    @Test
    void createRejectsUnsupportedFieldAndDuplicateFieldPath()
    {
        when(supplierMapper.selectByIdForUpdate(10L)).thenReturn(supplier(10L, 1));
        ServiceException unsupported = assertThrows(ServiceException.class,
                () -> service.create(saveRequest(10L, "NORMAL", "原因",
                        List.of(item("unknownField", "\"a\"", "\"b\"", "NORMAL"))), 99L));
        assertTrue(unsupported.getMessage().contains("不支持"));

        ServiceException duplicate = assertThrows(ServiceException.class,
                () -> service.create(saveRequest(10L, "NORMAL", "原因",
                        List.of(item("remark", "\"a\"", "\"b\"", "NORMAL"),
                                item("supplier.remark", "\"b\"", "\"c\"", "NORMAL"))), 99L));
        assertTrue(duplicate.getMessage().contains("重复"));
    }

    @Test
    void createRejectsEqualValuesAndItemCategoryAboveChangeType()
    {
        when(supplierMapper.selectByIdForUpdate(10L)).thenReturn(supplier(10L, 1));
        ServiceException equal = assertThrows(ServiceException.class,
                () -> service.create(saveRequest(10L, "NORMAL", "原因",
                        List.of(item("remark", "\"x\"", "x", "NORMAL"))), 99L));
        assertTrue(equal.getMessage().contains("不能相同"));

        ServiceException escalated = assertThrows(ServiceException.class,
                () -> service.create(saveRequest(10L, "NORMAL", "原因",
                        List.of(item("remark", "\"a\"", "\"b\"", "IMPORTANT"))), 99L));
        assertTrue(escalated.getMessage().contains("不能高于变更类型"));
    }

    @Test
    void updateOnlyAllowedInEditableStatusAndReplacesItems()
    {
        ScmSupplierChange change = change(1L, 10L, "NORMAL", "DRAFT", 3);
        when(changeMapper.selectByIdForUpdate(1L)).thenReturn(change);
        ScmSupplierChange other = change(2L, 10L, "NORMAL", "SUBMITTED", 3);
        when(changeMapper.selectByIdForUpdate(2L)).thenReturn(other);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(2L, saveRequest(null, "NORMAL", "修改",
                        List.of(item("remark", "\"a\"", "\"b\"", "NORMAL"))), 99L));
        assertEquals("当前状态不允许修改变更申请", ex.getMessage());

        ChangeVO vo = service.update(1L, saveRequest(null, "NORMAL", "修改地址",
                List.of(item("businessAddress", "\"旧\"", "\"新\"", "NORMAL"))), 99L);
        verify(itemMapper).deleteByChangeId(1L);
        ArgumentCaptor<ScmSupplierChangeItem> itemCaptor =
                ArgumentCaptor.forClass(ScmSupplierChangeItem.class);
        verify(itemMapper).insert(itemCaptor.capture());
        assertEquals("businessAddress", itemCaptor.getValue().getFieldPath());
        assertEquals("修改地址", change.getChangeReason());
        assertEquals("DRAFT", change.getChangeStatus());
        assertNotNull(change.getUpdatedAt());
        assertEquals("新", vo.items().get(0).newValue());
    }

    @Test
    void submitMovesEditableChangeToSubmitted()
    {
        ScmSupplierChange change = change(1L, 10L, "IMPORTANT", "DRAFT", 2);
        when(changeMapper.selectByIdForUpdate(1L)).thenReturn(change);
        when(itemMapper.selectByChangeId(1L)).thenReturn(List.of(itemEntity("legalRepresentative",
                "\"旧\"", "\"新\"", "IMPORTANT")));

        ChangeVO vo = service.submit(1L, 99L);

        assertEquals("SUBMITTED", change.getChangeStatus());
        assertNotNull(change.getSubmittedAt());
        assertNotNull(vo.submittedAt());
        verify(changeMapper).updateById(change);
    }

    @Test
    void submitRejectsWhenItemsMissing()
    {
        ScmSupplierChange change = change(1L, 10L, "IMPORTANT", "DRAFT", 2);
        when(changeMapper.selectByIdForUpdate(1L)).thenReturn(change);
        when(itemMapper.selectByChangeId(1L)).thenReturn(List.of());
        ServiceException ex = assertThrows(ServiceException.class, () -> service.submit(1L, 99L));
        assertEquals("变更明细不能为空", ex.getMessage());
    }

    @Test
    void cancelAllowsDraftOrReturnedOnly()
    {
        ScmSupplierChange draft = change(1L, 10L, "NORMAL", "DRAFT", 1);
        when(changeMapper.selectByIdForUpdate(1L)).thenReturn(draft);
        ChangeVO vo = service.cancel(1L, new ScmSupplierChangeDtos.ChangeActionRequest("不再变更"), 99L);
        assertEquals("CANCELLED", draft.getChangeStatus());
        assertEquals("CANCELLED", vo.changeStatus());

        ScmSupplierChange submitted = change(2L, 10L, "NORMAL", "SUBMITTED", 1);
        when(changeMapper.selectByIdForUpdate(2L)).thenReturn(submitted);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.cancel(2L, null, 99L));
        assertEquals("当前状态不允许取消变更申请", ex.getMessage());
    }

    @Test
    void reviewImportantRequiresPermissionAndMarksApprovedWithReviewRound()
    {
        ScmSupplierChange change = change(1L, 10L, "IMPORTANT", "SUBMITTED", 2);
        when(changeMapper.selectByIdForUpdate(1L)).thenReturn(change);
        when(reviewMapper.selectMaxRound(1L)).thenReturn(null);
        List<ScmSupplierChangeReview> reviews = new ArrayList<>();
        when(reviewMapper.insert(any(ScmSupplierChangeReview.class))).thenAnswer(inv -> {
            reviews.add(inv.getArgument(0));
            return 1;
        });

        ServiceException forbidden = assertThrows(ServiceException.class,
                () -> service.review(1L, reviewRequest(1, "APPROVED", "同意"), 77L, Set.of()));
        assertEquals(HttpStatus.FORBIDDEN, forbidden.getCode());
        verify(reviewMapper, never()).insert(any(ScmSupplierChangeReview.class));

        ChangeVO vo = service.review(1L, reviewRequest(1, "APPROVED", " 同意 "), 77L,
                Set.of("supplier:change:review"));
        ScmSupplierChangeReview review = reviews.get(0);
        assertEquals(1, review.getReviewRound());
        assertEquals(77L, review.getReviewerId());
        assertEquals("APPROVED", review.getReviewResult());
        assertEquals("同意", review.getReviewComment());
        assertNotNull(review.getReviewedAt());
        assertEquals("APPROVED", change.getChangeStatus());
        assertNotNull(change.getApprovedAt());
        assertEquals("APPROVED", vo.changeStatus());
        verify(masterService, never()).applyChange(anyLong(), any(), anyLong(), anyLong());
    }

    @Test
    void reviewHighRiskRequiresExtraPermission()
    {
        ScmSupplierChange change = change(1L, 10L, "HIGH_RISK", "SUBMITTED", 2);
        when(changeMapper.selectByIdForUpdate(1L)).thenReturn(change);
        ServiceException forbidden = assertThrows(ServiceException.class,
                () -> service.review(1L, reviewRequest(null, "APPROVED", "同意"), 77L,
                        Set.of("supplier:change:review")));
        assertEquals(HttpStatus.FORBIDDEN, forbidden.getCode());

        when(reviewMapper.selectMaxRound(1L)).thenReturn(null);
        ChangeVO vo = service.review(1L, reviewRequest(null, "APPROVED", "同意"), 77L,
                Set.of("supplier:change:review", "supplier:change:review:high-risk"));
        assertEquals("APPROVED", vo.changeStatus());
    }

    @Test
    void reviewReturnedCanResubmitAndNextReviewUsesNextRound()
    {
        ScmSupplierChange change = change(1L, 10L, "IMPORTANT", "SUBMITTED", 2);
        when(changeMapper.selectByIdForUpdate(1L)).thenReturn(change);
        when(reviewMapper.selectMaxRound(1L)).thenReturn(null);
        service.review(1L, reviewRequest(null, "RETURNED", "补充材料"), 77L,
                Set.of("supplier:change:review"));
        assertEquals("RETURNED", change.getChangeStatus());
        assertNull(change.getApprovedAt());

        when(itemMapper.selectByChangeId(1L)).thenReturn(List.of(itemEntity("remark",
                "\"a\"", "\"b\"", "IMPORTANT")));
        service.submit(1L, 99L);
        assertEquals("SUBMITTED", change.getChangeStatus());

        when(reviewMapper.selectMaxRound(1L)).thenReturn(1);
        ArgumentCaptor<ScmSupplierChangeReview> captor =
                ArgumentCaptor.forClass(ScmSupplierChangeReview.class);
        service.review(1L, reviewRequest(2, "APPROVED", "通过"), 78L,
                Set.of("supplier:change:review"));
        verify(reviewMapper, org.mockito.Mockito.times(2)).insert(captor.capture());
        assertEquals(2, captor.getAllValues().get(1).getReviewRound());
    }

    @Test
    void reviewRejectsNormalChangeAndInvalidResult()
    {
        ScmSupplierChange normal = change(1L, 10L, "NORMAL", "SUBMITTED", 1);
        when(changeMapper.selectByIdForUpdate(1L)).thenReturn(normal);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.review(1L, reviewRequest(null, "APPROVED", null), 77L,
                        Set.of("supplier:change:review")));
        assertEquals("普通变更无需审核，可直接应用", ex.getMessage());

        ScmSupplierChange important = change(2L, 10L, "IMPORTANT", "SUBMITTED", 1);
        when(changeMapper.selectByIdForUpdate(2L)).thenReturn(important);
        ServiceException invalid = assertThrows(ServiceException.class,
                () -> service.review(2L, reviewRequest(null, "UNKNOWN", null), 77L,
                        Set.of("supplier:change:review")));
        assertTrue(invalid.getMessage().contains("审核结果"));
    }

    @Test
    void reviewRejectsRoundMismatch()
    {
        ScmSupplierChange change = change(1L, 10L, "IMPORTANT", "SUBMITTED", 2);
        when(changeMapper.selectByIdForUpdate(1L)).thenReturn(change);
        when(reviewMapper.selectMaxRound(1L)).thenReturn(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.review(1L, reviewRequest(2, "APPROVED", null), 77L,
                        Set.of("supplier:change:review")));
        assertEquals(HttpStatus.CONFLICT, ex.getCode());
        verify(reviewMapper, never()).insert(any(ScmSupplierChangeReview.class));
    }

    @Test
    void normalApplyDirectlyUpdatesMasterAndMarksApplied()
    {
        ScmSupplierChange change = change(1L, 10L, "NORMAL", "DRAFT", 3);
        change.setChangeReason("更新地址");
        when(changeMapper.selectByIdForUpdate(1L)).thenReturn(change);
        List<ScmSupplierChangeItem> items = List.of(
                itemEntity("businessAddress", "\"旧地址\"", "\"新地址\"", "NORMAL"),
                itemEntity("remark", null, "\"新备注\"", "NORMAL"));
        when(itemMapper.selectByChangeId(1L)).thenReturn(items);
        ScmSupplier supplier = supplier(10L, 3);
        when(supplierMapper.selectByIdForUpdate(10L)).thenReturn(supplier);
        SupplierVO updated = new SupplierVO(10L, "SCM-SUP-10", "测试供应商", null, null, null, null, false,
                null, null, null, null, null, null, null, "APPROVED", "NOT_STARTED", "LOW", "NORMAL",
                null, null, 9001L, 4, "APPROVED", null, 1L, null, 99L, null);
        when(masterService.applyChange(eq(10L), any(ScmSupplierMasterDtos.SaveRequest.class), eq(1L), eq(99L)))
                .thenReturn(updated);

        ChangeVO vo = service.apply(1L, 99L);

        ArgumentCaptor<ScmSupplierMasterDtos.SaveRequest> requestCaptor =
                ArgumentCaptor.forClass(ScmSupplierMasterDtos.SaveRequest.class);
        verify(masterService).applyChange(eq(10L), requestCaptor.capture(), eq(1L), eq(99L));
        ScmSupplierMasterDtos.SaveRequest request = requestCaptor.getValue();
        assertEquals(3, request.profileVersion());
        assertEquals("测试供应商", request.supplierName());
        assertEquals("旧法定代表", request.legalRepresentative());
        assertEquals("新地址", request.businessAddress());
        assertEquals("新备注", request.remark());
        assertEquals("更新地址", request.changeReason());
        assertNull(request.categories());

        assertEquals("APPLIED", change.getChangeStatus());
        assertEquals(9001L, change.getAppliedProfileVersionId());
        assertNotNull(change.getAppliedAt());
        assertNotNull(change.getUpdatedAt());
        assertEquals("APPLIED", vo.changeStatus());
        assertEquals(9001L, vo.appliedProfileVersionId());
        verify(changeMapper).updateById(change);
    }

    @Test
    void applyRejectsProfileVersionConflictBeforeCallingMaster()
    {
        ScmSupplierChange change = change(1L, 10L, "NORMAL", "DRAFT", 3);
        when(changeMapper.selectByIdForUpdate(1L)).thenReturn(change);
        when(itemMapper.selectByChangeId(1L)).thenReturn(List.of(
                itemEntity("remark", "\"a\"", "\"b\"", "NORMAL")));
        when(supplierMapper.selectByIdForUpdate(10L)).thenReturn(supplier(10L, 4));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.apply(1L, 99L));
        assertEquals(HttpStatus.CONFLICT, ex.getCode());
        assertTrue(ex.getMessage().contains("版本"));
        verify(masterService, never()).applyChange(anyLong(), any(), anyLong(), anyLong());
        verify(changeMapper, never()).updateById(any(ScmSupplierChange.class));
    }

    @Test
    void applyImportantOrHighRiskRequiresApprovedStatus()
    {
        ScmSupplierChange important = change(1L, 10L, "IMPORTANT", "DRAFT", 2);
        when(changeMapper.selectByIdForUpdate(1L)).thenReturn(important);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.apply(1L, 99L));
        assertEquals("当前状态不允许应用变更申请", ex.getMessage());

        ScmSupplierChange highRisk = change(2L, 10L, "HIGH_RISK", "SUBMITTED", 2);
        when(changeMapper.selectByIdForUpdate(2L)).thenReturn(highRisk);
        ServiceException ex2 = assertThrows(ServiceException.class, () -> service.apply(2L, 99L));
        assertEquals("当前状态不允许应用变更申请", ex2.getMessage());
    }

    @Test
    void applyRejectsAlreadyAppliedChange()
    {
        ScmSupplierChange change = change(1L, 10L, "NORMAL", "APPLIED", 3);
        when(changeMapper.selectByIdForUpdate(1L)).thenReturn(change);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.apply(1L, 99L));
        assertEquals("当前状态不允许应用变更申请", ex.getMessage());
    }

    @Test
    void applyValidatesValueFormatForTypedFields()
    {
        ScmSupplierChange change = change(1L, 10L, "NORMAL", "DRAFT", 3);
        when(changeMapper.selectByIdForUpdate(1L)).thenReturn(change);
        when(itemMapper.selectByChangeId(1L)).thenReturn(List.of(
                itemEntity("establishmentDate", "\"2020-01-01\"", "\"not-a-date\"", "NORMAL")));
        when(supplierMapper.selectByIdForUpdate(10L)).thenReturn(supplier(10L, 3));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.apply(1L, 99L));
        assertTrue(ex.getMessage().contains("establishmentDate"));
        verify(masterService, never()).applyChange(anyLong(), any(), anyLong(), anyLong());
    }

    @Test
    void detailReturnsItemsAndReviewsAndPageValidatesFilters()
    {
        ScmSupplierChange change = change(1L, 10L, "NORMAL", "DRAFT", 2);
        when(changeMapper.selectById(1L)).thenReturn(change);
        when(itemMapper.selectByChangeId(1L)).thenReturn(List.of(
                itemEntity("remark", "\"a\"", "\"b\"", "NORMAL")));
        ChangeVO vo = service.detail(1L);
        assertEquals(1, vo.items().size());
        assertEquals("remark", vo.items().get(0).fieldPath());

        when(changeMapper.selectById(404L)).thenReturn(null);
        ServiceException missing = assertThrows(ServiceException.class, () -> service.detail(404L));
        assertEquals(HttpStatus.NOT_FOUND, missing.getCode());

        ServiceException invalidQuery = assertThrows(ServiceException.class,
                () -> service.page(new Page<>(1, 10), queryWithStatus("INVALID")));
        assertTrue(invalidQuery.getMessage().contains("变更状态"));
        verify(changeMapper, never()).selectPage(any(), any());
    }

    @Test
    void listReviewsChecksChangeExistsAndMapsRows()
    {
        when(changeMapper.selectById(1L)).thenReturn(change(1L, 10L, "IMPORTANT", "APPROVED", 2));
        ScmSupplierChangeReview review = new ScmSupplierChangeReview();
        review.setId(5L);
        review.setChangeId(1L);
        review.setReviewRound(1);
        review.setReviewerId(77L);
        review.setReviewResult("APPROVED");
        review.setReviewComment("同意");
        review.setReviewedAt(LocalDateTime.of(2026, 12, 23, 10, 0));
        review.setCreatedAt(LocalDateTime.of(2026, 12, 23, 10, 0));
        when(reviewMapper.selectByChangeId(1L)).thenReturn(List.of(review));
        var reviews = service.listReviews(1L);
        assertEquals(1, reviews.size());
        assertEquals("APPROVED", reviews.get(0).reviewResult());
        assertEquals(1, reviews.get(0).reviewRound());
    }

    private static ScmSupplierChangeDtos.ChangeSaveRequest saveRequest(Long supplierId, String type, String reason,
            List<ScmSupplierChangeDtos.ChangeItemInput> items)
    {
        return new ScmSupplierChangeDtos.ChangeSaveRequest(supplierId, type, reason, items);
    }

    private static ScmSupplierChangeDtos.ChangeItemInput item(String fieldPath, String oldValue, String newValue,
            String category)
    {
        return new ScmSupplierChangeDtos.ChangeItemInput(fieldPath, oldValue, newValue, category);
    }

    private static ScmSupplierChangeDtos.ChangeReviewRequest reviewRequest(Integer round, String result,
            String comment)
    {
        return new ScmSupplierChangeDtos.ChangeReviewRequest(round, result, comment);
    }

    private static ScmSupplierChangeDtos.ChangeQuery queryWithStatus(String status)
    {
        ScmSupplierChangeDtos.ChangeQuery query = new ScmSupplierChangeDtos.ChangeQuery();
        query.setChangeStatus(status);
        return query;
    }

    private static ScmSupplier supplier(Long id, int profileVersion)
    {
        ScmSupplier supplier = new ScmSupplier();
        supplier.setId(id);
        supplier.setSupplierCode("SCM-SUP-000010");
        supplier.setSupplierName("测试供应商");
        supplier.setSupplierNameEn("TEST SUPPLIER");
        supplier.setSupplierShortName("测试");
        supplier.setRegistrationCountryCode("CN");
        supplier.setRegistrationType("USCC");
        supplier.setLegalRepresentative("旧法定代表");
        supplier.setRegisteredAddress("旧注册地址");
        supplier.setBusinessAddress("旧经营地址");
        supplier.setEstablishmentDate(LocalDate.of(2020, 1, 1));
        supplier.setRegisteredCapital(new BigDecimal("1000.00"));
        supplier.setRegisteredCapitalCurrency("CNY");
        supplier.setBusinessScope("旧经营范围");
        supplier.setAdmissionStatus("APPROVED");
        supplier.setCooperationStatus("ACTIVE");
        supplier.setRiskLevel("LOW");
        supplier.setManagementLevelCode("NORMAL");
        supplier.setSupplierStatus("ACTIVE");
        supplier.setProfileVersion(profileVersion);
        supplier.setCurrentProfileVersionId(1000L);
        supplier.setCreatedBy(88L);
        supplier.setCreatedAt(LocalDateTime.of(2026, 12, 1, 10, 0));
        supplier.setUpdatedAt(LocalDateTime.of(2026, 12, 1, 10, 0));
        supplier.setDeleted(0);
        return supplier;
    }

    private static ScmSupplierChange change(Long id, Long supplierId, String type, String status,
            int baseProfileVersion)
    {
        ScmSupplierChange change = new ScmSupplierChange();
        change.setId(id);
        change.setChangeCode("SCM-CHG-202612-000001");
        change.setSupplierId(supplierId);
        change.setChangeType(type);
        change.setChangeStatus(status);
        change.setBaseProfileVersion(baseProfileVersion);
        change.setChangeReason("测试变更");
        change.setApplicantId(99L);
        change.setCreatedAt(LocalDateTime.of(2026, 12, 23, 9, 0));
        return change;
    }

    private static ScmSupplierChangeItem itemEntity(String fieldPath, String oldValue, String newValue,
            String category)
    {
        ScmSupplierChangeItem item = new ScmSupplierChangeItem();
        item.setId(100L);
        item.setChangeId(1L);
        item.setFieldPath(fieldPath);
        item.setOldValue(oldValue);
        item.setNewValue(newValue);
        item.setChangeCategory(category);
        item.setCreatedAt(LocalDateTime.of(2026, 12, 23, 9, 0));
        return item;
    }
}
