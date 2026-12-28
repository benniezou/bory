package com.bory.inventory.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.inventory.domain.InventoryBalance;
import com.bory.inventory.domain.InventoryTransaction;
import com.bory.inventory.integration.InventoryFreezeGuard;
import com.bory.inventory.mapper.InventoryBalanceMapper;
import com.bory.inventory.mapper.InventoryLotMapper;
import com.bory.inventory.mapper.InventoryReservationMapper;
import com.bory.inventory.mapper.InventoryTransactionMapper;
import com.bory.gad.site.mapper.SiteMapper;
import com.bory.system.service.IBusinessCodeService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;

/**
 * 红冲事务顺序契约：版本抢占 UPDATE ... WHERE version = ? → 写 REVERSE 台账 → 更新余额；
 * 抢占失败或台账唯一键冲突均不得落余额更新。纯 Mockito。
 */
@ExtendWith(MockitoExtension.class)
class InventoryPostingReverseCasOrderTest
{
    private static final Long BALANCE_ID = 8801L;

    @BeforeAll
    static void initTableInfo()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, InventoryTransaction.class);
    }

    @Mock
    private InventoryLotMapper lotMapper;
    @Mock
    private InventoryBalanceMapper balanceMapper;
    @Mock
    private InventoryTransactionMapper transactionMapper;
    @Mock
    private InventoryReservationMapper reservationMapper;
    @Mock
    private SiteMapper siteMapper;
    @Mock
    private IBusinessCodeService businessCodeService;
    @Mock
    private ApplicationEventPublisher eventPublisher;
    @Mock
    private InventoryFreezeGuard freezeGuard;

    @InjectMocks
    private InventoryPostingServiceImpl postingService;

    @Test
    void reverseInboundClaimsVersionBeforeLedgerAndUpdatesBalanceAfter()
    {
        InventoryBalance balance = balance("8", 7);
        when(transactionMapper.selectList(any())).thenReturn(List.of(original("TX-IN-CAS", "IN")));
        when(transactionMapper.selectCount(any())).thenReturn(0L);
        when(balanceMapper.selectByIdForUpdate(BALANCE_ID)).thenReturn(balance);
        when(balanceMapper.claimBalanceVersion(anyLong(), anyInt())).thenReturn(1);

        assertEquals(1, postingService.reverseInbound("STOCK_RECEIPT", 900L, "tester"));

        InOrder order = inOrder(balanceMapper, transactionMapper);
        order.verify(balanceMapper).selectByIdForUpdate(BALANCE_ID);
        order.verify(balanceMapper).claimBalanceVersion(BALANCE_ID, 7);
        order.verify(transactionMapper).insert(any(InventoryTransaction.class));
        order.verify(balanceMapper).updateById(balance);
        assertEquals(8, balance.getVersion());
    }

    @Test
    void reverseOutboundClaimsVersionBeforeLedgerAndUpdatesBalanceAfter()
    {
        InventoryBalance balance = balance("2", 4);
        when(transactionMapper.selectList(any())).thenReturn(List.of(original("TX-OUT-CAS", "OUT")));
        when(transactionMapper.selectCount(any())).thenReturn(0L);
        when(balanceMapper.selectByIdForUpdate(BALANCE_ID)).thenReturn(balance);
        when(balanceMapper.claimBalanceVersion(anyLong(), anyInt())).thenReturn(1);

        assertEquals(1, postingService.reverseOutbound(7002L, "tester"));

        InOrder order = inOrder(balanceMapper, transactionMapper);
        order.verify(balanceMapper).selectByIdForUpdate(BALANCE_ID);
        order.verify(balanceMapper).claimBalanceVersion(BALANCE_ID, 4);
        order.verify(transactionMapper).insert(any(InventoryTransaction.class));
        order.verify(balanceMapper).updateById(balance);
        assertEquals(5, balance.getVersion());
        assertEquals(0, balance.getOnHandQty().compareTo(new BigDecimal("7")));
    }

    @Test
    void claimMismatchAbortsBeforeLedgerInsertAndBalanceUpdate()
    {
        InventoryBalance balance = balance("8", 3);
        when(transactionMapper.selectList(any())).thenReturn(List.of(original("TX-IN-CONFLICT", "IN")));
        when(transactionMapper.selectCount(any())).thenReturn(0L);
        when(balanceMapper.selectByIdForUpdate(BALANCE_ID)).thenReturn(balance);
        when(balanceMapper.claimBalanceVersion(anyLong(), anyInt())).thenReturn(0);

        assertThrows(OptimisticLockingFailureException.class,
                () -> postingService.reverseInbound("STOCK_RECEIPT", 900L, "tester"));

        verify(transactionMapper, never()).insert(any(InventoryTransaction.class));
        verify(balanceMapper, never()).updateById(any(InventoryBalance.class));
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void duplicateLedgerInsertAbortsBeforeBalanceUpdate()
    {
        InventoryBalance balance = balance("2", 1);
        when(transactionMapper.selectList(any())).thenReturn(List.of(original("TX-OUT-DUP", "OUT")));
        when(transactionMapper.selectCount(any())).thenReturn(0L);
        when(balanceMapper.selectByIdForUpdate(BALANCE_ID)).thenReturn(balance);
        when(balanceMapper.claimBalanceVersion(anyLong(), anyInt())).thenReturn(1);
        when(transactionMapper.insert(any(InventoryTransaction.class)))
                .thenThrow(new DuplicateKeyException("duplicate idempotent_key"));

        assertThrows(DuplicateKeyException.class,
                () -> postingService.reverseOutbound(7002L, "tester"));

        verify(balanceMapper, never()).updateById(any(InventoryBalance.class));
        verify(eventPublisher, never()).publishEvent(any());
    }

    private static InventoryTransaction original(String txNo, String direction)
    {
        InventoryTransaction tx = new InventoryTransaction();
        tx.setTxNo(txNo);
        tx.setBalanceId(BALANCE_ID);
        tx.setMaterialId(6001L);
        tx.setMaterialCode("MAT-CAS-1");
        tx.setChangeQty(new BigDecimal("5"));
        tx.setUnitCost(new BigDecimal("2"));
        tx.setDocType("IN".equals(direction) ? "STOCK_RECEIPT" : "STOCK_ISSUE");
        tx.setDocId("IN".equals(direction) ? 900L : 7002L);
        tx.setDocNo("DOC-CAS-1");
        tx.setDirection(direction);
        tx.setBizType("IN".equals(direction) ? "RECEIPT" : "ISSUE");
        return tx;
    }

    private static InventoryBalance balance(String onHand, Integer version)
    {
        InventoryBalance balance = new InventoryBalance();
        balance.setId(BALANCE_ID);
        balance.setMaterialId(6001L);
        balance.setMaterialCode("MAT-CAS-1");
        balance.setWarehouseSiteId(100L);
        balance.setZoneSiteId(110L);
        balance.setLocationSiteId(111L);
        balance.setLotNo("");
        balance.setStockStatus("AVAILABLE");
        balance.setOnHandQty(new BigDecimal(onHand));
        balance.setReservedQty(BigDecimal.ZERO);
        balance.setFrozenQty(BigDecimal.ZERO);
        balance.setAvailableQty(new BigDecimal(onHand));
        balance.setUnitCost(new BigDecimal("2"));
        balance.setVersion(version);
        return balance;
    }
}
