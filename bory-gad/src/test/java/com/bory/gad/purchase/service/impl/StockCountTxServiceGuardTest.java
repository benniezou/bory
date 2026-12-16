package com.bory.gad.purchase.service.impl;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.purchase.PurchaseGuardTestBase;
import com.bory.gad.purchase.PurchaseTestSupport;
import com.bory.gad.purchase.constants.SupplyActions;
import com.bory.gad.purchase.domain.StockCount;
import com.bory.gad.purchase.domain.StockCountLine;
import com.bory.gad.purchase.dto.StockCountEntryItem;
import com.bory.gad.purchase.dto.StockCountRecountItem;
import com.bory.gad.purchase.mapper.StockBalanceMapper;
import com.bory.gad.purchase.mapper.StockCountLineMapper;
import com.bory.gad.purchase.mapper.StockCountMapper;
import com.bory.gad.purchase.mapper.StockTransactionMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 盘点写事务守卫：差异必须写原因、差异须复盘后提交、复盘人不得与初盘人相同。
 */
class StockCountTxServiceGuardTest extends PurchaseGuardTestBase {

    private StockCountMapper countMapper;

    private StockCountLineMapper lineMapper;

    private StockBalanceMapper balanceMapper;

    private StockTransactionMapper transactionMapper;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private BusinessNumberGenerator numberGenerator;

    private StockCountTxService txService;

    @BeforeAll
    static void initTables() {
        PurchaseTestSupport.initTableInfo();
    }

    @BeforeEach
    void setUp() {
        countMapper = mock(StockCountMapper.class);
        lineMapper = mock(StockCountLineMapper.class);
        balanceMapper = mock(StockBalanceMapper.class);
        transactionMapper = mock(StockTransactionMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        txService = new StockCountTxService(countMapper, lineMapper, balanceMapper, transactionMapper,
                auditTrail, idempotencyGuard, numberGenerator);
        setOperator(2L);
    }

    private StockCount count(String status) {
        StockCount count = new StockCount();
        count.setId(50L);
        count.setCompanyId(1L);
        count.setCountNo("GAD-CT-000001");
        count.setStatus(status);
        return count;
    }

    private StockCountLine line(String lineStatus) {
        StockCountLine line = new StockCountLine();
        line.setId(60L);
        line.setCountId(50L);
        line.setLineNo(1);
        line.setBookQty(new BigDecimal("10"));
        line.setLineStatus(lineStatus);
        return line;
    }

    @Test
    void entry_withDifferenceAndNoReasonIsRejected() {
        when(lineMapper.selectList(any())).thenReturn(List.of(line(StockCountLine.LINE_PENDING)));
        StockCountEntryItem item = new StockCountEntryItem();
        item.setLineId(60L);
        item.setCountedQty(new BigDecimal("8"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.entry(1L, count(StockCount.STATUS_COUNTING), List.of(item), operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("第 1 行存在盘点差异，必须填写差异原因"));
    }

    @Test
    void entry_withMatchingQtyAndNoReasonSucceedsAndMovesHeaderToCounting() {
        when(lineMapper.selectList(any())).thenReturn(List.of(line(StockCountLine.LINE_PENDING)));
        when(lineMapper.update(any(StockCountLine.class), any())).thenReturn(1);
        when(countMapper.update(any(StockCount.class), any())).thenReturn(1);
        StockCountEntryItem item = new StockCountEntryItem();
        item.setLineId(60L);
        item.setCountedQty(new BigDecimal("10"));

        assertDoesNotThrow(() -> txService.entry(1L, count(StockCount.STATUS_RELEASED),
                List.of(item), operator, "k", "fp"));

        verify(auditTrail).logStatus(1L, "GAD_STOCK_COUNT", 50L, StatusLog.DIM_BUSINESS,
                StockCount.STATUS_RELEASED, StockCount.STATUS_COUNTING, SupplyActions.ENTRY, operator, null);
        verify(idempotencyGuard).record(eq("GAD_STOCK_COUNT"), eq("k"), eq("fp"), eq(50L), eq(1L), eq(2L));
    }

    @Test
    void recount_bySameCounterIsRejected() {
        StockCountLine line = line(StockCountLine.LINE_COUNTED);
        line.setCounterId(2L);
        line.setCountedQty(new BigDecimal("8"));
        when(lineMapper.selectList(any())).thenReturn(List.of(line));
        StockCountRecountItem item = new StockCountRecountItem();
        item.setLineId(60L);
        item.setRecountQty(new BigDecimal("8"));
        item.setDifferenceReason("复核");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.recount(1L, count(StockCount.STATUS_COUNTING), List.of(item),
                        operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("第 1 行复盘人不能与初盘人为同一人"));
    }

    @Test
    void submit_withPendingLineIsRejected() {
        when(lineMapper.selectList(any())).thenReturn(List.of(line(StockCountLine.LINE_PENDING)));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.submit(1L, count(StockCount.STATUS_COUNTING), operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("第 1 行尚未录入实盘数量，不能提交"));
    }

    @Test
    void submit_withDifferenceNotRecountedIsRejected() {
        StockCountLine line = line(StockCountLine.LINE_COUNTED);
        line.setCountedQty(new BigDecimal("8"));
        when(lineMapper.selectList(any())).thenReturn(List.of(line));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.submit(1L, count(StockCount.STATUS_COUNTING), operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("第 1 行存在盘点差异，须复盘后方可提交"));
    }

    @Test
    void submit_withRecountButNoReasonIsRejected() {
        StockCountLine line = line(StockCountLine.LINE_RECOUNTED);
        line.setCountedQty(new BigDecimal("8"));
        line.setRecountQty(new BigDecimal("8"));
        when(lineMapper.selectList(any())).thenReturn(List.of(line));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.submit(1L, count(StockCount.STATUS_COUNTING), operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("第 1 行盘点差异缺少差异原因"));
    }

    @Test
    void submit_withMatchedLinesTransitionsToSubmitted() {
        StockCountLine line = line(StockCountLine.LINE_COUNTED);
        line.setCountedQty(new BigDecimal("10"));
        when(lineMapper.selectList(any())).thenReturn(List.of(line));
        when(countMapper.update(any(StockCount.class), any())).thenReturn(1);

        assertDoesNotThrow(() -> txService.submit(1L, count(StockCount.STATUS_COUNTING), operator, "k", "fp"));

        verify(auditTrail).logStatus(1L, "GAD_STOCK_COUNT", 50L, StatusLog.DIM_BUSINESS,
                StockCount.STATUS_COUNTING, StockCount.STATUS_SUBMITTED, SupplyActions.SUBMIT, operator, null);
        verify(idempotencyGuard).record(eq("GAD_STOCK_COUNT"), eq("k"), anyString(), eq(50L), eq(1L), eq(2L));
    }
}
