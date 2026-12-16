package com.bory.gad.purchase.service.impl;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.purchase.PurchaseGuardTestBase;
import com.bory.gad.purchase.PurchaseTestSupport;
import com.bory.gad.purchase.constants.SupplyActions;
import com.bory.gad.purchase.domain.StockReversal;
import com.bory.gad.purchase.domain.StockTransaction;
import com.bory.gad.purchase.dto.StockReversalUpsertRequest;
import com.bory.gad.purchase.mapper.StockReversalMapper;
import com.bory.gad.purchase.mapper.StockTransactionMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 库存冲销：冲销数量上限、重复冲销互斥、申请/审核/过账三角色分离。
 */
class StockReversalServiceImplGuardTest extends PurchaseGuardTestBase {

    private StockReversalMapper reversalMapper;

    private StockTransactionMapper transactionMapper;

    private StockReversalTxService txService;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private BusinessNumberGenerator numberGenerator;

    private StockReversalServiceImpl service;

    @BeforeAll
    static void initTables() {
        PurchaseTestSupport.initTableInfo();
    }

    @BeforeEach
    void setUp() {
        reversalMapper = mock(StockReversalMapper.class);
        transactionMapper = mock(StockTransactionMapper.class);
        txService = mock(StockReversalTxService.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        service = new StockReversalServiceImpl(reversalMapper, transactionMapper, txService,
                idempotencyGuard, companyScopeResolver, numberGenerator);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    private StockReversal reversal(long id, String status) {
        StockReversal reversal = new StockReversal();
        reversal.setId(id);
        reversal.setCompanyId(1L);
        reversal.setReversalNo("GAD-RV-000001");
        reversal.setStatus(status);
        reversal.setApplicantId(8L);
        reversal.setReviewerId(9L);
        return reversal;
    }

    private StockTransaction txn(long id, String qty) {
        StockTransaction txn = new StockTransaction();
        txn.setId(id);
        txn.setCompanyId(1L);
        txn.setQuantity(new BigDecimal(qty));
        txn.setDirection(StockTransaction.DIRECTION_OUT);
        txn.setTransactionType(StockTransaction.TYPE_ISSUE);
        txn.setBusinessType("GAD_STOCK_ISSUE");
        txn.setBusinessId(55L);
        txn.setBusinessLineId(77L);
        return txn;
    }

    private StockReversalUpsertRequest request(String qty) {
        StockReversalUpsertRequest request = new StockReversalUpsertRequest();
        request.setCompanyId(1L);
        request.setOriginalTransactionId(100L);
        request.setReversalQty(qty == null ? null : new BigDecimal(qty));
        request.setReversalReason("数量录错");
        return request;
    }

    @Test
    void create_quantityExceedingOriginalIsRejected() {
        when(transactionMapper.selectOne(any())).thenReturn(txn(100L, "10"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request("15"), "k"));

        assertTrue(ex.getMessage().contains("冲销数量不能超过原流水数量 10"));
    }

    @Test
    void create_whenActiveReversalExistsIsRejected() {
        when(transactionMapper.selectOne(any())).thenReturn(txn(100L, "10"));
        when(reversalMapper.selectCount(any())).thenReturn(1L);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request("5"), "k"));

        assertTrue(ex.getMessage().contains("该流水已存在处理中或已过账的冲销单"));
        verify(txService, never()).create(any(), any(), anyString(), anyString());
    }

    @Test
    void create_withoutQtyBuildsFullReversalAndDelegates() {
        when(transactionMapper.selectOne(any())).thenReturn(txn(100L, "10"));
        when(reversalMapper.selectCount(any())).thenReturn(0L);
        when(numberGenerator.next(eq("GAD_STOCK_REVERSAL"), any())).thenReturn("GAD-RV-000001");
        when(txService.create(any(StockReversal.class), eq(operator), eq("k"), anyString())).thenReturn(1000L);
        setOperator(2L);

        String result = service.create(request(null), "k");

        assertEquals("1000", result);
        ArgumentCaptor<StockReversal> captor = ArgumentCaptor.forClass(StockReversal.class);
        verify(txService).create(captor.capture(), eq(operator), eq("k"), anyString());
        StockReversal created = captor.getValue();
        assertEquals(StockReversal.STATUS_DRAFT, created.getStatus());
        assertEquals(StockReversal.TYPE_FULL, created.getReversalType());
        assertEquals(new BigDecimal("10"), created.getReversalQty());
        assertEquals(Long.valueOf(100L), created.getOriginalTransactionId());
        assertEquals("GAD_STOCK_ISSUE", created.getOriginalType());
        assertEquals(Long.valueOf(55L), created.getOriginalBusinessId());
        assertEquals(Long.valueOf(77L), created.getOriginalLineId());
        assertEquals(Long.valueOf(2L), created.getApplicantId());
        assertEquals("GAD-RV-000001", created.getReversalNo());
        assertEquals("数量录错", created.getReversalReason());
    }

    @Test
    void create_partialQtyMarksPartialType() {
        when(transactionMapper.selectOne(any())).thenReturn(txn(100L, "10"));
        when(reversalMapper.selectCount(any())).thenReturn(0L);
        when(numberGenerator.next(eq("GAD_STOCK_REVERSAL"), any())).thenReturn("GAD-RV-000002");
        when(txService.create(any(StockReversal.class), eq(operator), eq("k"), anyString())).thenReturn(1001L);

        service.create(request("4"), "k");

        ArgumentCaptor<StockReversal> captor = ArgumentCaptor.forClass(StockReversal.class);
        verify(txService).create(captor.capture(), eq(operator), eq("k"), anyString());
        assertEquals(StockReversal.TYPE_PARTIAL, captor.getValue().getReversalType());
        assertEquals(new BigDecimal("4"), captor.getValue().getReversalQty());
    }

    @Test
    void approve_byApplicantIsRejected() {
        StockReversal current = reversal(30L, StockReversal.STATUS_SUBMITTED);
        current.setApplicantId(2L);
        when(txService.selectInCompany(1L, 30L)).thenReturn(current);
        setOperator(2L);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.approve(1L, 30L, "同意", "k"));

        assertTrue(ex.getMessage().contains("不能由申请人本人审批"));
        verify(txService, never()).transition(any(), any(), anyString(), any(), any(), any(), any(),
                any(), any(), any(), anyString(), anyString());
    }

    @Test
    void post_byReviewerIsRejected() {
        StockReversal current = reversal(30L, StockReversal.STATUS_APPROVED);
        current.setApplicantId(8L);
        current.setReviewerId(2L);
        when(txService.selectInCompany(1L, 30L)).thenReturn(current);
        setOperator(2L);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.post(1L, 30L, "k"));

        assertTrue(ex.getMessage().contains("过账人不能是申请人或审核人本人"));
        verify(txService, never()).post(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void post_byThirdPersonDelegates() {
        StockReversal current = reversal(30L, StockReversal.STATUS_APPROVED);
        current.setApplicantId(8L);
        current.setReviewerId(9L);
        when(txService.selectInCompany(1L, 30L)).thenReturn(current);
        setOperator(2L);

        service.post(1L, 30L, "k");

        verify(txService).post(eq(1L), eq(current), eq(operator), eq("k"), anyString());
    }

    @Test
    void cancel_ofPostedReversalIsRejected() {
        StockReversal current = reversal(30L, StockReversal.STATUS_POSTED);
        when(txService.selectInCompany(1L, 30L)).thenReturn(current);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 30L, "撤销", "k"));

        assertTrue(ex.getMessage().contains("已过账或已取消的冲销单不能取消"));
    }

    @Test
    void availableActions_applicantCannotReviewOwnReversal() {
        StockReversal current = reversal(30L, StockReversal.STATUS_SUBMITTED);
        current.setApplicantId(2L);
        when(txService.selectInCompany(1L, 30L)).thenReturn(current);

        setOperator(2L);
        List<String> own = service.availableActions(1L, 30L);
        assertFalse(own.contains(SupplyActions.CONFIRM));
        assertFalse(own.contains(SupplyActions.REJECT));
        assertTrue(own.contains(SupplyActions.CANCEL));

        setOperator(3L);
        List<String> other = service.availableActions(1L, 30L);
        assertTrue(other.contains(SupplyActions.CONFIRM));
        assertTrue(other.contains(SupplyActions.REJECT));
    }
}
