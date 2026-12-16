package com.bory.gad.purchase.service.impl;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.purchase.PurchaseGuardTestBase;
import com.bory.gad.purchase.PurchaseTestSupport;
import com.bory.gad.purchase.constants.SupplyActions;
import com.bory.gad.purchase.domain.Item;
import com.bory.gad.purchase.domain.StockBalance;
import com.bory.gad.purchase.domain.StockWarning;
import com.bory.gad.purchase.dto.StockWarningActionRequest;
import com.bory.gad.purchase.mapper.ItemMapper;
import com.bory.gad.purchase.mapper.StockBalanceMapper;
import com.bory.gad.purchase.mapper.StockWarningMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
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

/**
 * 安全库存/补货预警：四级判定、活跃预警去重刷新、状态迁移守卫。
 */
class StockWarningServiceImplTest extends PurchaseGuardTestBase {

    private StockWarningMapper warningMapper;

    private ItemMapper itemMapper;

    private StockBalanceMapper balanceMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private BusinessNumberGenerator numberGenerator;

    private AuditTrail auditTrail;

    private StockWarningServiceImpl service;

    @BeforeAll
    static void initTables() {
        PurchaseTestSupport.initTableInfo();
    }

    @BeforeEach
    void setUp() {
        warningMapper = mock(StockWarningMapper.class);
        itemMapper = mock(ItemMapper.class);
        balanceMapper = mock(StockBalanceMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        auditTrail = mock(AuditTrail.class);
        service = new StockWarningServiceImpl(warningMapper, itemMapper, balanceMapper,
                idempotencyGuard, companyScopeResolver, numberGenerator, auditTrail);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(numberGenerator.next(eq("GAD_STOCK_WARNING"), any())).thenReturn("GAD-WN-000001");
    }

    private Item item(long id, String min, String safety, String max) {
        Item item = new Item();
        item.setId(id);
        item.setCompanyId(1L);
        item.setItemCode("IT-" + id);
        item.setItemName("物品" + id);
        item.setUnitCode("PCS");
        item.setStatus("ACTIVE");
        item.setInventoryControl(1);
        item.setMinStockQty(min == null ? null : new BigDecimal(min));
        item.setSafetyStockQty(safety == null ? null : new BigDecimal(safety));
        item.setMaxStockQty(max == null ? null : new BigDecimal(max));
        return item;
    }

    private StockBalance balance(long itemId, String onHand, String available) {
        StockBalance balance = new StockBalance();
        balance.setCompanyId(1L);
        balance.setItemId(itemId);
        balance.setLocationId(201L);
        balance.setLotNo("");
        balance.setOnHandQty(new BigDecimal(onHand));
        balance.setAvailableQty(new BigDecimal(available));
        return balance;
    }

    private StockWarning warning(long id, String status) {
        StockWarning warning = new StockWarning();
        warning.setId(id);
        warning.setCompanyId(1L);
        warning.setWarningNo("GAD-WN-000001");
        warning.setWarningType(StockWarning.TYPE_LOW_STOCK);
        warning.setStatus(status);
        return warning;
    }

    private StockWarning captureInserted() {
        ArgumentCaptor<StockWarning> captor = ArgumentCaptor.forClass(StockWarning.class);
        verify(warningMapper).insert(captor.capture());
        return captor.getValue();
    }

    @Test
    void evaluate_outOfStockRaisesCriticalWarning() {
        when(itemMapper.selectList(any())).thenReturn(List.of(item(11L, "5", "8", "100")));
        when(balanceMapper.selectList(any())).thenReturn(List.of(balance(11L, "5", "0")));
        when(warningMapper.selectOne(any())).thenReturn(null);

        int touched = service.evaluate(1L, "k");

        assertEquals(1, touched);
        StockWarning created = captureInserted();
        assertEquals(StockWarning.TYPE_OUT_OF_STOCK, created.getWarningType());
        assertEquals(StockWarning.LEVEL_CRITICAL, created.getWarningLevel());
        assertEquals(new BigDecimal("0"), created.getCurrentQty());
        assertEquals(new BigDecimal("5"), created.getThresholdQty());
        assertEquals(new BigDecimal("8"), created.getSuggestedQty());
        assertEquals(StockWarning.STATUS_OPEN, created.getStatus());
        assertEquals("GAD-WN-000001", created.getWarningNo());
        assertEquals(Long.valueOf(1L), created.getCompanyId());
        assertEquals(Long.valueOf(11L), created.getItemId());
        assertNull(created.getLocationId());
        assertNotNull(created.getTriggeredAt());
        verify(auditTrail).logStatus(eq(1L), eq("GAD_STOCK_WARNING"), isNull(), eq(StatusLog.DIM_BUSINESS),
                isNull(), eq(StockWarning.STATUS_OPEN), eq(SupplyActions.EVALUATE), eq(operator), isNull());
        verify(idempotencyGuard).record(eq("GAD_STOCK_WARNING"), eq("k"), anyString(), eq(1L), eq(1L), eq(2L));
    }

    @Test
    void evaluate_belowMinRaisesHighLowStockWarning() {
        when(itemMapper.selectList(any())).thenReturn(List.of(item(11L, "5", "8", "100")));
        when(balanceMapper.selectList(any())).thenReturn(List.of(balance(11L, "3", "3")));
        when(warningMapper.selectOne(any())).thenReturn(null);

        int touched = service.evaluate(1L, "k");

        assertEquals(1, touched);
        StockWarning created = captureInserted();
        assertEquals(StockWarning.TYPE_LOW_STOCK, created.getWarningType());
        assertEquals(StockWarning.LEVEL_HIGH, created.getWarningLevel());
        assertEquals(new BigDecimal("3"), created.getCurrentQty());
        assertEquals(new BigDecimal("5"), created.getThresholdQty());
        assertEquals(new BigDecimal("5"), created.getSuggestedQty());
    }

    @Test
    void evaluate_belowSafetyOnlyRaisesMediumWarning() {
        when(itemMapper.selectList(any())).thenReturn(List.of(item(12L, null, "10", null)));
        when(balanceMapper.selectList(any())).thenReturn(List.of(balance(12L, "6", "6")));
        when(warningMapper.selectOne(any())).thenReturn(null);

        int touched = service.evaluate(1L, "k");

        assertEquals(1, touched);
        StockWarning created = captureInserted();
        assertEquals(StockWarning.TYPE_LOW_STOCK, created.getWarningType());
        assertEquals(StockWarning.LEVEL_MEDIUM, created.getWarningLevel());
        assertEquals(new BigDecimal("10"), created.getThresholdQty());
        assertEquals(new BigDecimal("4"), created.getSuggestedQty());
    }

    @Test
    void evaluate_aboveMaxRaisesOverStockWarning() {
        when(itemMapper.selectList(any())).thenReturn(List.of(item(11L, "5", "8", "100")));
        when(balanceMapper.selectList(any())).thenReturn(List.of(balance(11L, "120", "120")));
        when(warningMapper.selectOne(any())).thenReturn(null);

        int touched = service.evaluate(1L, "k");

        assertEquals(1, touched);
        StockWarning created = captureInserted();
        assertEquals(StockWarning.TYPE_OVER_STOCK, created.getWarningType());
        assertEquals(StockWarning.LEVEL_LOW, created.getWarningLevel());
        assertEquals(new BigDecimal("120"), created.getCurrentQty());
        assertEquals(new BigDecimal("100"), created.getThresholdQty());
        assertEquals(BigDecimal.ZERO, created.getSuggestedQty());
    }

    @Test
    void evaluate_healthyStockProducesNoWarning() {
        when(itemMapper.selectList(any())).thenReturn(List.of(item(11L, "5", "8", "100")));
        when(balanceMapper.selectList(any())).thenReturn(List.of(balance(11L, "50", "50")));

        int touched = service.evaluate(1L, "k");

        assertEquals(0, touched);
        verify(warningMapper, never()).insert(any(StockWarning.class));
        verify(idempotencyGuard).record(eq("GAD_STOCK_WARNING"), eq("k"), anyString(), eq(0L), eq(1L), eq(2L));
    }

    @Test
    void evaluate_nonStockManagedItemIsIgnored() {
        Item item = item(13L, "5", "8", "100");
        item.setInventoryControl(0);
        when(itemMapper.selectList(any())).thenReturn(List.of(item));
        when(balanceMapper.selectList(any())).thenReturn(List.of(balance(13L, "0", "0")));

        int touched = service.evaluate(1L, "k");

        assertEquals(0, touched);
        verify(warningMapper, never()).insert(any(StockWarning.class));
    }

    @Test
    void evaluate_refreshesExistingActiveWarningInsteadOfDuplicating() {
        when(itemMapper.selectList(any())).thenReturn(List.of(item(11L, "5", "8", "100")));
        when(balanceMapper.selectList(any())).thenReturn(List.of(balance(11L, "3", "3")));
        when(warningMapper.selectOne(any())).thenReturn(warning(99L, StockWarning.STATUS_OPEN));

        int touched = service.evaluate(1L, "k");

        assertEquals(1, touched);
        ArgumentCaptor<StockWarning> captor = ArgumentCaptor.forClass(StockWarning.class);
        verify(warningMapper).updateById(captor.capture());
        StockWarning patch = captor.getValue();
        assertEquals(Long.valueOf(99L), patch.getId());
        assertEquals(StockWarning.LEVEL_HIGH, patch.getWarningLevel());
        assertEquals(new BigDecimal("3"), patch.getCurrentQty());
        assertEquals(new BigDecimal("5"), patch.getThresholdQty());
        assertEquals(new BigDecimal("5"), patch.getSuggestedQty());
        assertNotNull(patch.getTriggeredAt());
        verify(warningMapper, never()).insert(any(StockWarning.class));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void acknowledge_nonOpenWarningIsRejected() {
        when(warningMapper.selectOne(any())).thenReturn(warning(30L, StockWarning.STATUS_PROCESSING));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.acknowledge(1L, 30L, "k"));

        assertTrue(ex.getMessage().contains("仅待确认的预警可确认"));
        verify(warningMapper, never()).update(any(StockWarning.class), any());
    }

    @Test
    void acknowledge_openWarningTransitionsAndLogs() {
        when(warningMapper.selectOne(any())).thenReturn(warning(30L, StockWarning.STATUS_OPEN));
        when(warningMapper.update(any(StockWarning.class), any())).thenReturn(1);

        service.acknowledge(1L, 30L, "k");

        ArgumentCaptor<StockWarning> patchCaptor = ArgumentCaptor.forClass(StockWarning.class);
        verify(warningMapper).update(patchCaptor.capture(), any());
        assertEquals(StockWarning.STATUS_ACKNOWLEDGED, patchCaptor.getValue().getStatus());
        assertEquals(Long.valueOf(2L), patchCaptor.getValue().getAcknowledgedBy());
        verify(auditTrail).logStatus(1L, "GAD_STOCK_WARNING", 30L, StatusLog.DIM_BUSINESS,
                StockWarning.STATUS_OPEN, StockWarning.STATUS_ACKNOWLEDGED, SupplyActions.ACKNOWLEDGE,
                operator, null);
        verify(idempotencyGuard).record(eq("GAD_STOCK_WARNING"), eq("k"), anyString(), eq(30L), eq(1L), eq(2L));
    }

    @Test
    void close_withoutHandlingResultIsRejected() {
        when(warningMapper.selectOne(any())).thenReturn(warning(30L, StockWarning.STATUS_PROCESSING));
        StockWarningActionRequest request = new StockWarningActionRequest();
        request.setHandlingResult("  ");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.close(1L, 30L, request, "k"));

        assertTrue(ex.getMessage().contains("处理结果不能为空"));
    }

    @Test
    void ignore_withoutReasonIsRejected() {
        when(warningMapper.selectOne(any())).thenReturn(warning(30L, StockWarning.STATUS_OPEN));
        StockWarningActionRequest request = new StockWarningActionRequest();
        request.setReason("");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.ignore(1L, 30L, request, "k"));

        assertTrue(ex.getMessage().contains("忽略原因不能为空"));
    }
}
