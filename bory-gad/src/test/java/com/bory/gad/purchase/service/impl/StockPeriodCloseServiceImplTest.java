package com.bory.gad.purchase.service.impl;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.purchase.PurchaseGuardTestBase;
import com.bory.gad.purchase.PurchaseTestSupport;
import com.bory.gad.purchase.domain.StockBalance;
import com.bory.gad.purchase.domain.StockPeriodClose;
import com.bory.gad.purchase.domain.StockPeriodSnapshot;
import com.bory.gad.purchase.domain.StockTransaction;
import com.bory.gad.purchase.dto.StockPeriodCloseGenerateRequest;
import com.bory.gad.purchase.mapper.ItemMapper;
import com.bory.gad.purchase.mapper.StockBalanceMapper;
import com.bory.gad.purchase.mapper.StockPeriodCloseMapper;
import com.bory.gad.purchase.mapper.StockPeriodSnapshotMapper;
import com.bory.gad.purchase.mapper.StockTransactionMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 库存月结：未来期间拒绝、重复期间拒绝、期初反推公式与快照字段。
 */
class StockPeriodCloseServiceImplTest extends PurchaseGuardTestBase {

    private StockPeriodCloseMapper closeMapper;

    private StockPeriodSnapshotMapper snapshotMapper;

    private StockBalanceMapper balanceMapper;

    private StockTransactionMapper transactionMapper;

    private ItemMapper itemMapper;

    private StockPeriodCloseTxService txService;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private StockPeriodCloseServiceImpl service;

    @BeforeAll
    static void initTables() {
        PurchaseTestSupport.initTableInfo();
    }

    @BeforeEach
    void setUp() {
        closeMapper = mock(StockPeriodCloseMapper.class);
        snapshotMapper = mock(StockPeriodSnapshotMapper.class);
        balanceMapper = mock(StockBalanceMapper.class);
        transactionMapper = mock(StockTransactionMapper.class);
        itemMapper = mock(ItemMapper.class);
        txService = mock(StockPeriodCloseTxService.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new StockPeriodCloseServiceImpl(closeMapper, snapshotMapper, balanceMapper,
                transactionMapper, itemMapper, txService, idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    private StockPeriodCloseGenerateRequest request(String periodCode) {
        StockPeriodCloseGenerateRequest request = new StockPeriodCloseGenerateRequest();
        request.setCompanyId(1L);
        request.setPeriodCode(periodCode);
        return request;
    }

    private StockTransaction txn(String type, String direction, String qty, LocalDateTime at) {
        StockTransaction txn = new StockTransaction();
        txn.setCompanyId(1L);
        txn.setItemId(101L);
        txn.setLocationId(201L);
        txn.setLotNo(null);
        txn.setTransactionType(type);
        txn.setDirection(direction);
        txn.setQuantity(new BigDecimal(qty));
        txn.setTransactionAt(at);
        return txn;
    }

    private StockBalance balance() {
        StockBalance balance = new StockBalance();
        balance.setCompanyId(1L);
        balance.setItemId(101L);
        balance.setLocationId(201L);
        balance.setLotNo(null);
        balance.setUnitCode("PCS");
        balance.setOnHandQty(new BigDecimal("10"));
        balance.setAverageUnitCost(new BigDecimal("2"));
        balance.setInventoryAmount(new BigDecimal("20.00"));
        return balance;
    }

    @Test
    void generate_futurePeriodIsRejected() {
        String future = YearMonth.now().plusMonths(1).toString();

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.generate(request(future), "k"));

        assertTrue(ex.getMessage().contains("不能生成未来期间的月结"));
    }

    @Test
    void generate_existingNonReopenedPeriodIsRejected() {
        String period = YearMonth.now().minusMonths(1).toString();
        StockPeriodClose existing = new StockPeriodClose();
        existing.setId(55L);
        existing.setCompanyId(1L);
        existing.setPeriodCode(period);
        existing.setCloseVersion(1);
        existing.setStatus(StockPeriodClose.STATUS_OPEN);
        when(closeMapper.selectOne(any())).thenReturn(existing);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.generate(request(period), "k"));

        assertTrue(ex.getMessage().contains("该期间已存在月结记录"));
    }

    @Test
    void generate_withoutBalancesIsRejected() {
        String period = YearMonth.now().minusMonths(1).toString();
        when(closeMapper.selectOne(any())).thenReturn(null);
        when(balanceMapper.selectList(any())).thenReturn(List.of());

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.generate(request(period), "k"));

        assertTrue(ex.getMessage().contains("当前没有可快照的库存余额"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void generate_buildsSnapshotWithOpeningBackCalculation() {
        String period = YearMonth.now().minusMonths(1).toString();
        YearMonth ym = YearMonth.parse(period);
        LocalDateTime periodStart = ym.atDay(1).atStartOfDay();
        LocalDateTime periodEnd = ym.plusMonths(1).atDay(1).atStartOfDay();
        StockPeriodCloseGenerateRequest request = request(period);
        request.setRemark("月度结账");
        when(closeMapper.selectOne(any())).thenReturn(null);
        when(balanceMapper.selectList(any())).thenReturn(List.of(balance()));
        when(transactionMapper.selectList(any())).thenReturn(List.of(
                txn(StockTransaction.TYPE_INBOUND, StockTransaction.DIRECTION_IN, "4", periodStart.plusDays(1)),
                txn(StockTransaction.TYPE_RETURN, StockTransaction.DIRECTION_IN, "2", periodStart.plusDays(2)),
                txn(StockTransaction.TYPE_ISSUE, StockTransaction.DIRECTION_OUT, "1", periodStart.plusDays(3)),
                txn(StockTransaction.TYPE_TRANSFER_IN, StockTransaction.DIRECTION_IN, "3", periodStart.plusDays(4)),
                txn(StockTransaction.TYPE_TRANSFER_OUT, StockTransaction.DIRECTION_OUT, "2", periodStart.plusDays(5)),
                txn(StockTransaction.TYPE_SCRAP, StockTransaction.DIRECTION_OUT, "1", periodStart.plusDays(6)),
                txn(StockTransaction.TYPE_COUNT_GAIN, StockTransaction.DIRECTION_IN, "1", periodStart.plusDays(7)),
                txn(StockTransaction.TYPE_COUNT_LOSS, StockTransaction.DIRECTION_OUT, "1", periodStart.plusDays(8))));
        when(txService.generate(any(StockPeriodClose.class), anyList(), eq(operator), eq("k"), anyString()))
                .thenReturn(900L);

        String result = service.generate(request, "k");

        assertEquals("900", result);
        ArgumentCaptor<StockPeriodClose> closeCaptor = ArgumentCaptor.forClass(StockPeriodClose.class);
        ArgumentCaptor<List<StockPeriodSnapshot>> snapshotCaptor = ArgumentCaptor.forClass(List.class);
        verify(txService).generate(closeCaptor.capture(), snapshotCaptor.capture(),
                eq(operator), eq("k"), anyString());
        StockPeriodClose close = closeCaptor.getValue();
        assertEquals(period, close.getPeriodCode());
        assertEquals(Integer.valueOf(1), close.getCloseVersion());
        assertEquals(StockPeriodClose.STATUS_OPEN, close.getStatus());
        assertEquals(Integer.valueOf(1), close.getTotalItemCount());
        assertEquals(new BigDecimal("10"), close.getTotalStockQty());
        assertEquals(new BigDecimal("20.00"), close.getTotalStockAmount());
        assertEquals(periodEnd, close.getTransactionCutoff());
        assertEquals("月度结账", close.getRemark());
        assertNotNull(close.getCheckResult());
        assertTrue(close.getCheckResult().contains("\"balanceCount\":1"));
        assertTrue(close.getCheckResult().contains("\"transactionCount\":8"));

        List<StockPeriodSnapshot> snapshots = snapshotCaptor.getValue();
        assertEquals(1, snapshots.size());
        StockPeriodSnapshot snapshot = snapshots.get(0);
        assertEquals(Long.valueOf(101L), snapshot.getItemId());
        assertEquals(Long.valueOf(201L), snapshot.getLocationId());
        assertEquals("", snapshot.getLotNo());
        assertEquals(new BigDecimal("5"), snapshot.getOpeningQty());
        assertEquals(new BigDecimal("4"), snapshot.getInboundQty());
        assertEquals(new BigDecimal("2"), snapshot.getReturnQty());
        assertEquals(new BigDecimal("1"), snapshot.getIssueQty());
        assertEquals(new BigDecimal("3"), snapshot.getTransferInQty());
        assertEquals(new BigDecimal("2"), snapshot.getTransferOutQty());
        assertEquals(new BigDecimal("1"), snapshot.getScrapQty());
        assertEquals(new BigDecimal("0"), snapshot.getAdjustmentQty());
        assertEquals(new BigDecimal("10"), snapshot.getClosingQty());
        assertEquals(new BigDecimal("2"), snapshot.getUnitCost());
        assertEquals(new BigDecimal("20.00"), snapshot.getClosingAmount());
    }

    @Test
    void generate_reopenedPeriodCreatesNextVersion() {
        String period = YearMonth.now().minusMonths(1).toString();
        StockPeriodClose reopened = new StockPeriodClose();
        reopened.setId(55L);
        reopened.setCompanyId(1L);
        reopened.setPeriodCode(period);
        reopened.setCloseVersion(1);
        reopened.setStatus(StockPeriodClose.STATUS_REOPENED);
        when(closeMapper.selectOne(any())).thenReturn(reopened);
        StockBalance zero = new StockBalance();
        zero.setCompanyId(1L);
        zero.setItemId(101L);
        zero.setLocationId(201L);
        zero.setLotNo("");
        zero.setUnitCode("PCS");
        zero.setOnHandQty(BigDecimal.ZERO);
        zero.setAverageUnitCost(BigDecimal.ZERO);
        zero.setInventoryAmount(BigDecimal.ZERO);
        when(balanceMapper.selectList(any())).thenReturn(List.of(zero));
        when(transactionMapper.selectList(any())).thenReturn(List.of());
        when(txService.generate(any(StockPeriodClose.class), anyList(), eq(operator), eq("k"), anyString()))
                .thenReturn(901L);

        String result = service.generate(request(period), "k");

        assertEquals("901", result);
        ArgumentCaptor<StockPeriodClose> closeCaptor = ArgumentCaptor.forClass(StockPeriodClose.class);
        verify(txService).generate(closeCaptor.capture(), anyList(), eq(operator), eq("k"), anyString());
        assertEquals(Integer.valueOf(2), closeCaptor.getValue().getCloseVersion());
        assertEquals(StockPeriodClose.STATUS_OPEN, closeCaptor.getValue().getStatus());
    }
}
