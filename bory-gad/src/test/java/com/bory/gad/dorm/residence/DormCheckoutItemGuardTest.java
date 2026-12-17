package com.bory.gad.dorm.residence;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.dorm.base.constants.DormBaseConstants;
import com.bory.gad.dorm.base.service.IDormBusinessHistoryService;
import com.bory.gad.dorm.residence.constants.DormResidenceConstants;
import com.bory.gad.dorm.residence.domain.DormCheckoutApplication;
import com.bory.gad.dorm.residence.domain.DormCheckoutItem;
import com.bory.gad.dorm.residence.dto.DormCheckoutItemCheckRequest;
import com.bory.gad.dorm.residence.dto.DormCheckoutItemQuery;
import com.bory.gad.dorm.residence.dto.DormCheckoutItemReplaceRequest;
import com.bory.gad.dorm.residence.dto.DormCheckoutItemRequest;
import com.bory.gad.dorm.residence.mapper.DormCheckoutApplicationMapper;
import com.bory.gad.dorm.residence.mapper.DormCheckoutItemMapper;
import com.bory.gad.dorm.residence.service.impl.DormCheckoutItemServiceImpl;
import com.bory.gad.dorm.residence.service.impl.DormCheckoutItemTxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 退宿物品明细：父申请公司归属校验、仅草稿可维护/核对/删除、整体替换幂等重放、事务与快照。 */
class DormCheckoutItemGuardTest extends DormResidenceGuardTestBase {

    private DormCheckoutItemTxService txMock;

    private DormCheckoutItemTxService realTx;

    private DormCheckoutItemMapper itemMapper;

    private DormCheckoutApplicationMapper checkoutMapper;

    private IDormBusinessHistoryService businessHistoryService;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private DormCheckoutItemServiceImpl service;

    @BeforeEach
    void setUp() {
        txMock = mock(DormCheckoutItemTxService.class);
        itemMapper = mock(DormCheckoutItemMapper.class);
        checkoutMapper = mock(DormCheckoutApplicationMapper.class);
        businessHistoryService = mock(IDormBusinessHistoryService.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        realTx = new DormCheckoutItemTxService(itemMapper, businessHistoryService, auditTrail,
                idempotencyGuard);
        service = new DormCheckoutItemServiceImpl(txMock, itemMapper, checkoutMapper, idempotencyGuard,
                companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.requireKey("k2")).thenReturn("k2");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(itemMapper.update(isNull(), any())).thenReturn(1);
        when(itemMapper.delete(any())).thenReturn(1);
    }

    private static DormCheckoutApplication checkout(long id, long companyId, String status) {
        DormCheckoutApplication checkout = new DormCheckoutApplication();
        checkout.setId(id);
        checkout.setCompanyId(companyId);
        checkout.setCheckoutNo("GAD-DC000009");
        checkout.setAllocationId(500L);
        checkout.setEmployeeId(9L);
        checkout.setStatus(status);
        return checkout;
    }

    private static DormCheckoutItem item(long id, long checkoutId) {
        DormCheckoutItem item = new DormCheckoutItem();
        item.setId(id);
        item.setCheckoutApplicationId(checkoutId);
        item.setItemType("KEY");
        item.setItemName("门禁钥匙");
        item.setExpectedQuantity(new BigDecimal("2"));
        item.setActualQuantity(null);
        item.setItemCondition("NORMAL");
        item.setDeductionAmount(null);
        item.setInspectionNote("完好");
        return item;
    }

    private static DormCheckoutItemRequest request(String type, String name) {
        DormCheckoutItemRequest request = new DormCheckoutItemRequest();
        request.setItemType(type);
        request.setItemName(name);
        request.setExpectedQuantity(new BigDecimal("1"));
        request.setActualQuantity(new BigDecimal("1"));
        request.setItemCondition("normal");
        request.setDeductionAmount(BigDecimal.ZERO);
        request.setInspectionNote(" 备注 ");
        return request;
    }

    @Test
    void page_requiresCheckoutIdAndParentCompanyOwnership() {
        ServiceException nullQuery = assertThrows(ServiceException.class, () -> service.page(null));
        assertEquals("查询条件不能为空", nullQuery.getMessage());

        DormCheckoutItemQuery missingCheckout = new DormCheckoutItemQuery();
        missingCheckout.setCompanyId(1L);
        ServiceException idEx = assertThrows(ServiceException.class, () -> service.page(missingCheckout));
        assertTrue(idEx.getMessage().contains("退宿申请ID"));

        DormCheckoutItemQuery query = new DormCheckoutItemQuery();
        query.setCompanyId(1L);
        query.setCheckoutApplicationId(900L);
        when(checkoutMapper.selectById(900L)).thenReturn(checkout(900L, 2L, "DRAFT"));
        ServiceException parentEx = assertThrows(ServiceException.class, () -> service.page(query));
        assertEquals("退宿申请不存在或无权访问", parentEx.getMessage());

        when(checkoutMapper.selectById(900L)).thenReturn(checkout(900L, 1L, "DRAFT"));
        Page<DormCheckoutItem> page = new Page<>(1, 10, 1);
        page.setRecords(List.of(item(700L, 900L)));
        when(itemMapper.selectPage(any(), any())).thenReturn(page);
        query.setItemType("key");
        query.setItemCondition("normal");
        query.setKeyword(" 钥匙 ");
        var result = service.page(query);
        assertEquals(1, result.getRecords().size());
        assertEquals("700", result.getRecords().get(0).getId());
        assertEquals("900", result.getRecords().get(0).getCheckoutApplicationId());
        verify(itemMapper).selectPage(any(), any());
    }

    @Test
    void detail_enforcesParentCompanyOwnership() {
        when(itemMapper.selectById(700L)).thenReturn(item(700L, 900L));
        when(checkoutMapper.selectById(900L)).thenReturn(checkout(900L, 2L, "DRAFT"));
        ServiceException ex = assertThrows(ServiceException.class, () -> service.detail(1L, 700L));
        assertEquals("退宿物品明细不存在或无权访问", ex.getMessage());

        when(itemMapper.selectById(701L)).thenReturn(null);
        ServiceException missingEx = assertThrows(ServiceException.class, () -> service.detail(1L, 701L));
        assertEquals("退宿物品明细不存在或无权访问", missingEx.getMessage());
    }

    @Test
    void replace_normalizesItemsOnlyDraftAndReplaysCount() {
        DormCheckoutItemReplaceRequest request = new DormCheckoutItemReplaceRequest();
        request.setCompanyId(1L);
        request.setCheckoutApplicationId(900L);
        List<DormCheckoutItemRequest> items = new ArrayList<>();
        items.add(request("key", " 门禁钥匙 "));
        request.setItems(items);

        when(checkoutMapper.selectById(900L)).thenReturn(checkout(900L, 1L, "SUBMITTED"));
        ServiceException draftEx = assertThrows(ServiceException.class, () -> service.replace(request, "k"));
        assertEquals("仅草稿(DRAFT)状态的退宿申请可维护物品明细", draftEx.getMessage());

        when(checkoutMapper.selectById(900L)).thenReturn(checkout(900L, 1L, "DRAFT"));
        when(txMock.replace(any(), any(), anyString(), any(), anyString(), anyString())).thenReturn(1);
        assertEquals(1, service.replace(request, "k"));
        ArgumentCaptor<List<DormCheckoutItem>> itemsCaptor = ArgumentCaptor.forClass(List.class);
        verify(txMock).replace(any(DormCheckoutApplication.class), itemsCaptor.capture(),
                anyString(), eq(operator), eq("k"), anyString());
        DormCheckoutItem normalized = itemsCaptor.getValue().get(0);
        assertNull(normalized.getId());
        assertEquals("KEY", normalized.getItemType());
        assertEquals("门禁钥匙", normalized.getItemName());
        assertEquals("NORMAL", normalized.getItemCondition());
        assertEquals("备注", normalized.getInspectionNote());

        when(idempotencyGuard.findReplayResult(eq(DormResidenceConstants.BIZ_CHECKOUT_ITEM), eq("k"),
                anyString())).thenReturn(900L);
        when(itemMapper.selectCount(any())).thenReturn(3L);
        assertEquals(3, service.replace(request, "k"));
        verify(txMock).replace(any(), any(), anyString(), any(), anyString(), anyString());
    }

    @Test
    void replace_rejectsNullItemElement() {
        DormCheckoutItemReplaceRequest request = new DormCheckoutItemReplaceRequest();
        request.setCompanyId(1L);
        request.setCheckoutApplicationId(900L);
        List<DormCheckoutItemRequest> items = new ArrayList<>();
        items.add(null);
        request.setItems(items);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.replace(request, "k"));
        assertEquals("物品明细不能为空", ex.getMessage());
    }

    @Test
    void delete_draftOnlyAndOwnership() {
        DormCheckoutApplication submitted = checkout(900L, 1L, "SUBMITTED");
        when(itemMapper.selectById(700L)).thenReturn(item(700L, 900L));
        when(checkoutMapper.selectById(900L)).thenReturn(submitted);
        ServiceException draftEx = assertThrows(ServiceException.class, () -> service.delete(1L, 700L, "k"));
        assertEquals("仅草稿(DRAFT)状态的退宿申请可删除物品明细", draftEx.getMessage());
        verify(txMock, never()).delete(any(), any(), anyString(), any(), anyString(), anyString());

        when(checkoutMapper.selectById(900L)).thenReturn(checkout(900L, 1L, "DRAFT"));
        service.delete(1L, 700L, "k");
        verify(txMock).delete(any(DormCheckoutApplication.class), any(DormCheckoutItem.class), anyString(),
                eq(operator), eq("k"), anyString());

        when(itemMapper.selectById(702L)).thenReturn(null);
        ServiceException missingEx = assertThrows(ServiceException.class, () -> service.delete(1L, 702L, "k"));
        assertEquals("退宿物品明细不存在或无权访问", missingEx.getMessage());
    }

    @Test
    void check_preservesUnspecifiedFieldsAndOnlyDraft() {
        DormCheckoutItem original = item(700L, 900L);
        when(itemMapper.selectById(700L)).thenReturn(original);
        when(checkoutMapper.selectById(900L)).thenReturn(checkout(900L, 1L, "DRAFT"));
        DormCheckoutItemCheckRequest request = new DormCheckoutItemCheckRequest();
        request.setItemCondition("damaged");
        request.setInspectionNote(" 有划痕 ");
        service.check(1L, 700L, request, "k");
        ArgumentCaptor<DormCheckoutItem> patchCaptor = ArgumentCaptor.forClass(DormCheckoutItem.class);
        verify(txMock).check(any(DormCheckoutApplication.class), eq(original), patchCaptor.capture(),
                anyString(), eq(operator), eq("k"), anyString());
        DormCheckoutItem patch = patchCaptor.getValue();
        assertEquals("KEY", patch.getItemType());
        assertEquals("门禁钥匙", patch.getItemName());
        assertEquals(new BigDecimal("2"), patch.getExpectedQuantity());
        assertNull(patch.getActualQuantity());
        assertEquals("DAMAGED", patch.getItemCondition());
        assertNull(patch.getDeductionAmount());
        assertEquals("有划痕", patch.getInspectionNote());

        DormCheckoutItemCheckRequest second = new DormCheckoutItemCheckRequest();
        second.setActualQuantity(new BigDecimal("1.5"));
        second.setDeductionAmount(new BigDecimal("20"));
        service.check(1L, 700L, second, "k2");
        ArgumentCaptor<DormCheckoutItem> secondCaptor = ArgumentCaptor.forClass(DormCheckoutItem.class);
        verify(txMock).check(any(), any(), secondCaptor.capture(), anyString(), eq(operator), eq("k2"),
                anyString());
        DormCheckoutItem secondPatch = secondCaptor.getValue();
        assertEquals(new BigDecimal("1.5"), secondPatch.getActualQuantity());
        assertEquals(new BigDecimal("20"), secondPatch.getDeductionAmount());
        assertEquals("完好", secondPatch.getInspectionNote());

        when(checkoutMapper.selectById(900L)).thenReturn(checkout(900L, 1L, "CONFIRMED"));
        ServiceException draftEx = assertThrows(ServiceException.class,
                () -> service.check(1L, 700L, request, "k"));
        assertEquals("仅草稿(DRAFT)状态的退宿申请可核对物品明细", draftEx.getMessage());
    }

    @Test
    void txReplace_deletesOldInsertsNewAndRecordsSnapshots() {
        DormCheckoutApplication draft = checkout(900L, 1L, "DRAFT");
        DormCheckoutItem existing = item(700L, 900L);
        when(itemMapper.selectList(any())).thenReturn(List.of(existing));
        when(itemMapper.insert(any(DormCheckoutItem.class))).thenAnswer(inv -> {
            DormCheckoutItem inserted = inv.getArgument(0);
            inserted.setId(710L);
            return 1;
        });
        DormCheckoutItem fresh = new DormCheckoutItem();
        fresh.setItemType("CARD");
        fresh.setItemName("门禁卡");
        List<DormCheckoutItem> items = new ArrayList<>();
        items.add(fresh);
        String reason = DormResidenceConstants.DEFAULT_CHECKOUT_ITEM_REPLACE_REASON;
        assertEquals(1, realTx.replace(draft, items, reason, operator, "k", "fp-replace"));
        assertEquals(900L, fresh.getCheckoutApplicationId());
        assertNotNull(fresh.getCreatedAt());
        verify(itemMapper).delete(any());
        verify(itemMapper).insert(fresh);
        ArgumentCaptor<String> beforeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_CHECKOUT), eq(900L),
                eq(DormBaseConstants.BIZ_CHANGE_UPDATE), beforeCaptor.capture(), afterCaptor.capture(),
                eq(reason), eq(2L));
        assertTrue(beforeCaptor.getValue().contains("门禁钥匙"));
        assertTrue(afterCaptor.getValue().contains("门禁卡"));
        verify(auditTrail).logStatus(eq(1L), eq(DormResidenceConstants.BIZ_CHECKOUT), eq(900L),
                eq(StatusLog.DIM_BUSINESS), eq("DRAFT"), eq("DRAFT"),
                eq(DormResidenceConstants.ACTION_REPLACE), eq(operator), eq(reason));
        verify(idempotencyGuard).record(eq(DormResidenceConstants.BIZ_CHECKOUT_ITEM), eq("k"),
                eq("fp-replace"), eq(900L), eq(1L), eq(2L));
    }

    @Test
    void txReplace_nonDraftRejected() {
        DormCheckoutApplication submitted = checkout(900L, 1L, "SUBMITTED");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> realTx.replace(submitted, List.of(), "维护", operator, "k", "fp"));
        assertEquals("仅草稿(DRAFT)状态的退宿申请可维护物品明细", ex.getMessage());
        verify(itemMapper, never()).delete(any());
    }

    @Test
    void txDelete_successAndZeroRowsConflict() {
        DormCheckoutApplication draft = checkout(900L, 1L, "DRAFT");
        DormCheckoutItem existing = item(700L, 900L);
        String reason = DormResidenceConstants.DEFAULT_CHECKOUT_ITEM_DELETE_REASON;
        realTx.delete(draft, existing, reason, operator, "k", "fp-delete");
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_CHECKOUT), eq(900L),
                eq(DormBaseConstants.BIZ_CHANGE_UPDATE), anyString(), afterCaptor.capture(), eq(reason),
                eq(2L));
        assertTrue(afterCaptor.getValue().contains("\"deleted\":true"));
        assertTrue(afterCaptor.getValue().contains("\"id\":\"700\""));
        verify(auditTrail).logStatus(eq(1L), eq(DormResidenceConstants.BIZ_CHECKOUT), eq(900L),
                eq(StatusLog.DIM_BUSINESS), eq("DRAFT"), eq("DRAFT"),
                eq(DormResidenceConstants.ACTION_DELETE), eq(operator), eq(reason));
        verify(idempotencyGuard).record(eq(DormResidenceConstants.BIZ_CHECKOUT_ITEM), eq("k"),
                eq("fp-delete"), eq(700L), eq(1L), eq(2L));

        when(itemMapper.delete(any())).thenReturn(0);
        ServiceException conflict = assertThrows(ServiceException.class,
                () -> realTx.delete(draft, existing, reason, operator, "k2", "fp2"));
        assertTrue(conflict.getMessage().contains("退宿物品明细"));
        assertTrue(conflict.getMessage().contains("已被他人修改或删除"));

        DormCheckoutApplication confirmed = checkout(900L, 1L, "CONFIRMED");
        ServiceException draftEx = assertThrows(ServiceException.class,
                () -> realTx.delete(confirmed, existing, reason, operator, "k3", "fp3"));
        assertEquals("仅草稿(DRAFT)状态的退宿申请可删除物品明细", draftEx.getMessage());
    }

    @Test
    void txCheck_mergesPatchMarksCheckedAndRecordsHistory() {
        DormCheckoutApplication draft = checkout(900L, 1L, "DRAFT");
        DormCheckoutItem existing = item(700L, 900L);
        DormCheckoutItem patch = item(700L, 900L);
        patch.setItemCondition("LOST");
        patch.setActualQuantity(new BigDecimal("0"));
        patch.setDeductionAmount(new BigDecimal("50"));
        patch.setInspectionNote("丢失一把");
        String reason = DormResidenceConstants.DEFAULT_CHECKOUT_ITEM_CHECK_REASON;
        realTx.check(draft, existing, patch, reason, operator, "k", "fp-check");
        verify(itemMapper).update(isNull(), any());
        ArgumentCaptor<String> beforeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_CHECKOUT), eq(900L),
                eq(DormBaseConstants.BIZ_CHANGE_UPDATE), beforeCaptor.capture(), afterCaptor.capture(),
                eq(reason), eq(2L));
        assertTrue(beforeCaptor.getValue().contains("\"itemCondition\":\"NORMAL\""));
        assertTrue(afterCaptor.getValue().contains("\"itemCondition\":\"LOST\""));
        assertTrue(afterCaptor.getValue().contains("\"checkedBy\":2"));
        assertTrue(afterCaptor.getValue().contains("丢失一把"));
        verify(auditTrail).logStatus(eq(1L), eq(DormResidenceConstants.BIZ_CHECKOUT), eq(900L),
                eq(StatusLog.DIM_BUSINESS), eq("DRAFT"), eq("DRAFT"),
                eq(DormResidenceConstants.ACTION_CHECK), eq(operator), eq(reason));
        verify(idempotencyGuard).record(eq(DormResidenceConstants.BIZ_CHECKOUT_ITEM), eq("k"),
                eq("fp-check"), eq(700L), eq(1L), eq(2L));

        when(itemMapper.update(isNull(), any())).thenReturn(0);
        ServiceException conflict = assertThrows(ServiceException.class,
                () -> realTx.check(draft, existing, patch, reason, operator, "k2", "fp2"));
        assertTrue(conflict.getMessage().contains("退宿物品明细"));

        DormCheckoutApplication submitted = checkout(900L, 1L, "SUBMITTED");
        ServiceException draftEx = assertThrows(ServiceException.class,
                () -> realTx.check(submitted, existing, patch, reason, operator, "k3", "fp3"));
        assertEquals("仅草稿(DRAFT)状态的退宿申请可核对物品明细", draftEx.getMessage());
    }
}
