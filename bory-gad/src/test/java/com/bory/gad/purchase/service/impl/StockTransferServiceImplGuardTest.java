package com.bory.gad.purchase.service.impl;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.purchase.PurchaseGuardTestBase;
import com.bory.gad.purchase.PurchaseTestSupport;
import com.bory.gad.purchase.constants.SupplyActions;
import com.bory.gad.purchase.domain.StockTransfer;
import com.bory.gad.purchase.domain.StockTransferLine;
import com.bory.gad.purchase.dto.StockTransferReceiveRequest;
import com.bory.gad.purchase.mapper.ItemMapper;
import com.bory.gad.purchase.mapper.StockTransferLineMapper;
import com.bory.gad.purchase.mapper.StockTransferMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 库存调拨：自审隔离、发运/接收人隔离、已发运禁取消。
 */
class StockTransferServiceImplGuardTest extends PurchaseGuardTestBase {

    private StockTransferTxService txService;

    private StockTransferMapper transferMapper;

    private StockTransferLineMapper lineMapper;

    private ItemMapper itemMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private BusinessNumberGenerator numberGenerator;

    private StockTransferServiceImpl service;

    @BeforeAll
    static void initTables() {
        PurchaseTestSupport.initTableInfo();
    }

    @BeforeEach
    void setUp() {
        txService = mock(StockTransferTxService.class);
        transferMapper = mock(StockTransferMapper.class);
        lineMapper = mock(StockTransferLineMapper.class);
        itemMapper = mock(ItemMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        service = new StockTransferServiceImpl(txService, transferMapper, lineMapper, itemMapper,
                idempotencyGuard, companyScopeResolver, numberGenerator);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    private StockTransfer transfer(long id, String status) {
        StockTransfer transfer = new StockTransfer();
        transfer.setId(id);
        transfer.setCompanyId(1L);
        transfer.setTransferNo("GAD-TF-000001");
        transfer.setStatus(status);
        transfer.setApplicantId(8L);
        transfer.setCreatedBy(9L);
        transfer.setReviewerId(7L);
        transfer.setShippedBy(5L);
        return transfer;
    }

    private StockTransferLine line(long id) {
        StockTransferLine line = new StockTransferLine();
        line.setId(id);
        line.setTransferId(10L);
        line.setLineNo(1);
        line.setItemId(5L);
        line.setTransferQty(new BigDecimal("2"));
        line.setShippedQty(new BigDecimal("2"));
        line.setReceivedQty(BigDecimal.ZERO);
        line.setLineStatus(StockTransferLine.LINE_SHIPPED);
        return line;
    }

    @Test
    void approve_byApplicantIsRejected() {
        StockTransfer current = transfer(10L, StockTransfer.STATUS_SUBMITTED);
        current.setApplicantId(2L);
        when(txService.selectInCompany(1L, 10L)).thenReturn(current);
        setOperator(2L);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.approve(1L, 10L, "同意", "k"));

        assertTrue(ex.getMessage().contains("不能由申请人/制单人本人审批"));
        verify(txService, never()).transition(any(), any(), anyString(), any(), any(), any(), any(),
                any(), any(), anyString(), anyString());
    }

    @Test
    void ship_byReviewerIsRejected() {
        StockTransfer current = transfer(10L, StockTransfer.STATUS_APPROVED);
        current.setReviewerId(2L);
        when(txService.selectInCompany(1L, 10L)).thenReturn(current);
        setOperator(2L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.ship(1L, 10L, "k"));

        assertTrue(ex.getMessage().contains("发运人不能是申请人、制单人或审核人本人"));
        verify(txService, never()).ship(any(), any(), anyList(), any(), any(), anyString());
    }

    @Test
    void ship_byOtherWarehouseKeeperDelegates() {
        StockTransfer current = transfer(10L, StockTransfer.STATUS_APPROVED);
        when(txService.selectInCompany(1L, 10L)).thenReturn(current);
        when(lineMapper.selectList(any())).thenReturn(List.of(line(100L)));
        setOperator(2L);

        service.ship(1L, 10L, "k");

        verify(txService).ship(eq(1L), eq(current), anyList(), eq(operator), eq("k"), anyString());
    }

    @Test
    void receive_byShipperIsRejected() {
        StockTransfer current = transfer(10L, StockTransfer.STATUS_IN_TRANSIT);
        current.setShippedBy(2L);
        when(txService.selectInCompany(1L, 10L)).thenReturn(current);
        setOperator(2L);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.receive(1L, 10L, new StockTransferReceiveRequest(), "k"));

        assertTrue(ex.getMessage().contains("接收人不能是申请人、制单人、审核人或发运人本人"));
        verify(txService, never()).receive(any(), any(), anyList(), any(), any(), anyString(), anyString());
    }

    @Test
    void receive_withoutItemsIsRejected() {
        StockTransfer current = transfer(10L, StockTransfer.STATUS_IN_TRANSIT);
        when(txService.selectInCompany(1L, 10L)).thenReturn(current);
        setOperator(2L);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.receive(1L, 10L, new StockTransferReceiveRequest(), "k"));

        assertTrue(ex.getMessage().contains("请至少填写一行接收明细"));
    }

    @Test
    void cancel_ofShippedTransferIsRejected() {
        StockTransfer current = transfer(10L, StockTransfer.STATUS_IN_TRANSIT);
        when(txService.selectInCompany(1L, 10L)).thenReturn(current);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 10L, "不需要了", "k"));

        assertTrue(ex.getMessage().contains("已发运或已完成的调拨单不能取消"));
    }

    @Test
    void cancel_ofApprovedTransferTransitionsToCancelled() {
        StockTransfer current = transfer(10L, StockTransfer.STATUS_APPROVED);
        when(txService.selectInCompany(1L, 10L)).thenReturn(current);
        setOperator(2L);

        service.cancel(1L, 10L, "不需要了", "k");

        ArgumentCaptor<StockTransfer> patchCaptor = ArgumentCaptor.forClass(StockTransfer.class);
        verify(txService).transition(eq(1L), eq(10L), eq(StockTransfer.STATUS_APPROVED),
                patchCaptor.capture(), eq(SupplyActions.CANCEL), isNull(), isNull(), eq("不需要了"),
                eq(operator), eq("k"), anyString());
        assertEquals(StockTransfer.STATUS_CANCELLED, patchCaptor.getValue().getStatus());
    }
}
