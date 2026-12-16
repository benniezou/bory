package com.bory.gad.purchase.service.impl;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.purchase.PurchaseGuardTestBase;
import com.bory.gad.purchase.PurchaseTestSupport;
import com.bory.gad.purchase.constants.SupplyActions;
import com.bory.gad.purchase.domain.Item;
import com.bory.gad.purchase.domain.StockFreeze;
import com.bory.gad.purchase.dto.StockFreezeUpsertRequest;
import com.bory.gad.purchase.mapper.ItemMapper;
import com.bory.gad.purchase.mapper.StockBalanceMapper;
import com.bory.gad.purchase.mapper.StockFreezeMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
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
 * 库存冻结：解冻复核人≠冻结人、仅冻结人可取消、无余额不可冻结。
 */
class StockFreezeServiceImplGuardTest extends PurchaseGuardTestBase {

    private StockFreezeMapper freezeMapper;

    private ItemMapper itemMapper;

    private StockBalanceMapper balanceMapper;

    private StockFreezeTxService txService;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private BusinessNumberGenerator numberGenerator;

    private StockFreezeServiceImpl service;

    @BeforeAll
    static void initTables() {
        PurchaseTestSupport.initTableInfo();
    }

    @BeforeEach
    void setUp() {
        freezeMapper = mock(StockFreezeMapper.class);
        itemMapper = mock(ItemMapper.class);
        balanceMapper = mock(StockBalanceMapper.class);
        txService = mock(StockFreezeTxService.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        service = new StockFreezeServiceImpl(freezeMapper, itemMapper, balanceMapper, txService,
                idempotencyGuard, companyScopeResolver, numberGenerator);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    private StockFreeze freeze(long id, long frozenBy) {
        StockFreeze freeze = new StockFreeze();
        freeze.setId(id);
        freeze.setCompanyId(1L);
        freeze.setFreezeNo("GAD-FZ-000001");
        freeze.setStatus(StockFreeze.STATUS_FROZEN);
        freeze.setFrozenBy(frozenBy);
        return freeze;
    }

    private Item item() {
        Item item = new Item();
        item.setId(5L);
        item.setCompanyId(1L);
        item.setItemCode("IT-005");
        item.setItemName("测试物品");
        item.setStatus("ACTIVE");
        item.setInventoryControl(1);
        return item;
    }

    @Test
    void release_byFrozenByIsRejected() {
        StockFreeze current = freeze(20L, 2L);
        when(txService.selectInCompany(1L, 20L)).thenReturn(current);
        setOperator(2L);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.release(1L, 20L, "解除冻结", "k"));

        assertTrue(ex.getMessage().contains("冻结人不能自行解冻"));
        verify(txService, never()).release(any(), any(), any(), any(), any(), any());
    }

    @Test
    void release_byOtherDelegates() {
        StockFreeze current = freeze(20L, 3L);
        when(txService.selectInCompany(1L, 20L)).thenReturn(current);
        setOperator(2L);

        service.release(1L, 20L, "复核通过", "k");

        verify(txService).release(eq(1L), eq(current), eq("复核通过"), eq(operator), eq("k"), anyString());
    }

    @Test
    void cancel_byNonFrozenIsRejected() {
        StockFreeze current = freeze(20L, 3L);
        when(txService.selectInCompany(1L, 20L)).thenReturn(current);
        setOperator(2L);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 20L, "误冻结", "k"));

        assertTrue(ex.getMessage().contains("仅冻结人本人可取消冻结"));
        verify(txService, never()).cancel(any(), any(), any(), any(), any(), any());
    }

    @Test
    void cancel_byFrozenByDelegates() {
        StockFreeze current = freeze(20L, 2L);
        when(txService.selectInCompany(1L, 20L)).thenReturn(current);

        service.cancel(1L, 20L, "误冻结", "k");

        verify(txService).cancel(eq(1L), eq(current), eq("误冻结"), eq(operator), eq("k"), anyString());
    }

    @Test
    void create_withNonPositiveQtyIsRejected() {
        StockFreezeUpsertRequest request = new StockFreezeUpsertRequest();
        request.setCompanyId(1L);
        request.setItemId(5L);
        request.setLocationId(6L);
        request.setFreezeQty(BigDecimal.ZERO);
        request.setFreezeReason("盘点冻结");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("冻结数量必须大于 0"));
    }

    @Test
    void create_withoutBalanceIsRejected() {
        StockFreezeUpsertRequest request = new StockFreezeUpsertRequest();
        request.setCompanyId(1L);
        request.setItemId(5L);
        request.setLocationId(6L);
        request.setFreezeQty(new BigDecimal("2"));
        request.setFreezeReason("盘点冻结");
        when(itemMapper.selectOne(any())).thenReturn(item());
        when(balanceMapper.selectByDimension(1L, 5L, 6L, "")).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("无库存余额，不能冻结"));
        verify(numberGenerator, never()).next(anyString(), isNull());
    }

    @Test
    void availableActions_ownerCanCancelOtherCanRelease() {
        StockFreeze current = freeze(20L, 2L);
        when(txService.selectInCompany(1L, 20L)).thenReturn(current);

        setOperator(2L);
        List<String> owner = service.availableActions(1L, 20L);
        assertTrue(owner.contains(SupplyActions.CANCEL));
        assertFalse(owner.contains(SupplyActions.RELEASE));

        setOperator(3L);
        List<String> others = service.availableActions(1L, 20L);
        assertTrue(others.contains(SupplyActions.RELEASE));
        assertFalse(others.contains(SupplyActions.CANCEL));
    }
}
