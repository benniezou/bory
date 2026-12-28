package com.bory.inventory.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.inventory.domain.InventoryBalance;
import com.bory.inventory.domain.InventoryTransaction;
import com.bory.inventory.domain.dto.CountAdjustCommand;
import com.bory.inventory.domain.dto.CountAdjustLine;
import com.bory.inventory.domain.dto.QcTransitionCommand;
import com.bory.inventory.domain.dto.QcTransitionLine;
import com.bory.inventory.integration.InventoryFreezeGuard;
import com.bory.inventory.mapper.InventoryBalanceMapper;
import com.bory.inventory.mapper.InventoryLotMapper;
import com.bory.inventory.mapper.InventoryReservationMapper;
import com.bory.inventory.mapper.InventoryTransactionMapper;
import com.bory.gad.site.domain.Site;
import com.bory.gad.site.mapper.SiteMapper;
import com.bory.system.service.IBusinessCodeService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

/**
 * B9 批 7 过账通道收口（BORY-12-0190/0191/0189）：
 * QC 状态搬运必须命中合法矩阵与状态枚举、搬运上限取可用量口径（含预占/冻结即整行拒绝）、
 * 落库后 available_qty 不为负；盘亏与入库/出库红冲复用同一道「冻结守卫 + 状态白名单」。
 * 纯 Mockito，不启 Spring 上下文。
 */
@ExtendWith(MockitoExtension.class)
class InventoryPostingQcTransitionGuardTest
{
    private static final Long WAREHOUSE_ID = 100L;
    private static final Long ZONE_ID = 110L;
    private static final Long LOCATION_ID = 111L;
    private static final Long MATERIAL_ID = 6001L;
    private static final String MATERIAL_CODE = "MAT-QC-1";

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

    // ---------- BORY-12-0190：矩阵 + 取值枚举 ----------

    @Test
    void qcTransitionRejectsIllegalPairBeforeAnyLock()
    {
        for (String[] pair : new String[][] {
                {"AVAILABLE", "REJECTED"}, {"SCRAP", "AVAILABLE"}, {"AVAILABLE", "SCRAP"}})
        {
            QcTransitionCommand command = qcCommand(qcLine(1, 9001L, pair[0], pair[1], "5"));

            ServiceException ex = assertThrows(ServiceException.class,
                    () -> postingService.postQcStatusTransition(command));

            assertTrue(ex.getMessage().contains(pair[0] + "→" + pair[1] + " 不在合法矩阵内"), ex.getMessage());
        }
        verify(balanceMapper, never()).selectByIdForUpdate(anyLong());
        verify(balanceMapper, never()).updateById(any(InventoryBalance.class));
        verify(transactionMapper, never()).insert(any(InventoryTransaction.class));
    }

    @Test
    void qcTransitionRejectsStatusOutsideEnum()
    {
        ServiceException ex = assertThrows(ServiceException.class, () -> postingService
                .postQcStatusTransition(qcCommand(qcLine(1, 9001L, "IQC_PENDING", "PASS", "5"))));
        assertTrue(ex.getMessage().contains("取值非法"), ex.getMessage());

        ServiceException ex2 = assertThrows(ServiceException.class, () -> postingService
                .postQcStatusTransition(qcCommand(qcLine(1, 9001L, "QA_HOLD", "HOLD", "5"))));
        assertTrue(ex2.getMessage().contains("取值非法"), ex2.getMessage());
        verify(balanceMapper, never()).selectByIdForUpdate(anyLong());
    }

    @Test
    void qcTransitionRejectsReopenedRejectedToAvailableWithConcessionHint()
    {
        // 台账收口决定：REJECTED→AVAILABLE 必须以让步接收单据为依据，本批一律拒绝且给可执行提示
        ServiceException ex = assertThrows(ServiceException.class, () -> postingService
                .postQcStatusTransition(qcCommand(qcLine(1, 9001L, "REJECTED", "AVAILABLE", "5"))));

        assertTrue(ex.getMessage().contains("让步接收"), ex.getMessage());
        assertTrue(ex.getMessage().contains("请通过让步接收单据流程处理"), ex.getMessage());
        verify(balanceMapper, never()).selectByIdForUpdate(anyLong());
    }

    @Test
    void qcTransitionAllowsTheThreeConsumerPairs()
    {
        // OutboxConsumeTask 依赖的三条配对必须放行：PASS→AVAILABLE、FAIL→REJECTED、REJECTED→SCRAP
        InventoryBalance s1 = balance(9001L, "IQC_PENDING", "5", "0", "0");
        InventoryBalance s2 = balance(9002L, "IQC_PENDING", "4", "0", "0");
        InventoryBalance s3 = balance(9003L, "REJECTED", "2", "0", "0");
        when(balanceMapper.selectByIdForUpdate(9001L)).thenReturn(s1);
        when(balanceMapper.selectByIdForUpdate(9002L)).thenReturn(s2);
        when(balanceMapper.selectByIdForUpdate(9003L)).thenReturn(s3);
        when(balanceMapper.selectForUpdate(eq(MATERIAL_ID), eq(WAREHOUSE_ID), eq(ZONE_ID), eq(LOCATION_ID),
                eq(""), eq("AVAILABLE"))).thenReturn(balance(9101L, "AVAILABLE", "0", "0", "0"));
        when(balanceMapper.selectForUpdate(eq(MATERIAL_ID), eq(WAREHOUSE_ID), eq(ZONE_ID), eq(LOCATION_ID),
                eq(""), eq("REJECTED"))).thenReturn(balance(9102L, "REJECTED", "0", "0", "0"));
        when(balanceMapper.selectForUpdate(eq(MATERIAL_ID), eq(WAREHOUSE_ID), eq(ZONE_ID), eq(LOCATION_ID),
                eq(""), eq("SCRAP"))).thenReturn(balance(9103L, "SCRAP", "0", "0", "0"));
        when(transactionMapper.selectCount(any())).thenReturn(0L);

        int written = postingService.postQcStatusTransition(qcCommand(
                qcLine(1, 9001L, "IQC_PENDING", "AVAILABLE", "5"),
                qcLine(2, 9002L, "IQC_PENDING", "REJECTED", "4"),
                qcLine(3, 9003L, "REJECTED", "SCRAP", "2")));

        assertEquals(3, written);
        assertEquals(0, s1.getOnHandQty().compareTo(BigDecimal.ZERO));
        assertEquals(0, s3.getOnHandQty().compareTo(BigDecimal.ZERO));
        verify(transactionMapper, times(6)).insert(any(InventoryTransaction.class));
        // 状态搬运不发布过账事件（总价值不变），该语义必须保持
        verify(eventPublisher, never()).publishEvent(any());
        // 三条非 HOLD 来源配对不得触发放行核验（收紧方向与 PASS 结论不受 0190 闸门约束）
        verify(freezeGuard, never()).assertHoldReleaseAuthorized(any(), any(), any(), any());
    }

    // ---------- BORY-12-0190：搬出 HOLD 的冻结一致性校验 + 处置留痕 ----------

    @Test
    void holdReleaseLinesMustPassFreezeConsistencyGuardAndCarryRemark()
    {
        InventoryBalance source = balance(9001L, "HOLD", "5", "0", "0");
        InventoryBalance target = balance(9101L, "AVAILABLE", "0", "0", "0");
        when(balanceMapper.selectByIdForUpdate(9001L)).thenReturn(source);
        when(balanceMapper.selectForUpdate(eq(MATERIAL_ID), eq(WAREHOUSE_ID), eq(ZONE_ID), eq(LOCATION_ID),
                eq(""), eq("AVAILABLE"))).thenReturn(target);
        when(transactionMapper.selectCount(any())).thenReturn(0L);

        QcTransitionLine line = qcLine(1, 9001L, "HOLD", "AVAILABLE", "5");
        line.setRemark("释放 5 件（QH 核准）");
        int written = postingService.postQcStatusTransition(qcCommand(line));

        assertEquals(1, written);
        ArgumentCaptor<BigDecimal> releaseQty = ArgumentCaptor.forClass(BigDecimal.class);
        verify(freezeGuard).assertHoldReleaseAuthorized(eq(5001L), eq("QC-2026-001"), eq("evt-1"),
                releaseQty.capture());
        assertEquals(0, releaseQty.getValue().compareTo(new BigDecimal("5")));
        // 处置留痕：OUT/IN 成对流水都携带「状态对；行备注」，按单号可回溯搬运轨迹
        ArgumentCaptor<InventoryTransaction> txs = ArgumentCaptor.forClass(InventoryTransaction.class);
        verify(transactionMapper, times(2)).insert(txs.capture());
        assertEquals("QC 状态搬运 HOLD→AVAILABLE；释放 5 件（QH 核准）", txs.getAllValues().get(0).getRemark());
        assertEquals("QC 状态搬运 HOLD→AVAILABLE；释放 5 件（QH 核准）", txs.getAllValues().get(1).getRemark());
    }

    @Test
    void holdReleaseRejectedWhenGuardDeniesBackingBeforeAnyWrite()
    {
        // 旁路调用（导入工具/MES 处置）拿不出 QUALITY_RELEASE 事件背书：闸门在任何加锁与落库前拒绝
        when(transactionMapper.selectCount(any())).thenReturn(0L);
        doThrow(new ServiceException("冻结库存搬出无放行单据：冻结单[QC-2026-001]事件[9]不存在或不是该冻结单的 QUALITY_RELEASE 释放事件"))
                .when(freezeGuard).assertHoldReleaseAuthorized(any(), any(), any(), any());

        ServiceException ex = assertThrows(ServiceException.class, () -> postingService
                .postQcStatusTransition(qcCommand(qcLine(1, 9001L, "HOLD", "AVAILABLE", "5"))));

        assertTrue(ex.getMessage().contains("无放行单据"), ex.getMessage());
        verify(balanceMapper, never()).selectByIdForUpdate(anyLong());
        verify(balanceMapper, never()).updateById(any(InventoryBalance.class));
        verify(transactionMapper, never()).insert(any(InventoryTransaction.class));
    }

    @Test
    void holdReleaseCheckIgnoresAlreadyAppliedLinesOnReplay()
    {
        // 幂等重放：行流水已存在 → 不重复计入待放行量，也不得再触发闸门（重试不再依赖放行依据）
        when(transactionMapper.selectCount(any())).thenReturn(1L);

        int written = postingService.postQcStatusTransition(qcCommand(qcLine(1, 9001L, "HOLD", "AVAILABLE", "5")));

        assertEquals(0, written);
        verify(freezeGuard, never()).assertHoldReleaseAuthorized(any(), any(), any(), any());
        verify(balanceMapper, never()).selectByIdForUpdate(anyLong());
    }

    // ---------- BORY-12-0191：可用量口径 + 不为负断言 ----------

    @Test
    void qcTransitionRejectsQtyOverAvailableAndPersistsNothing()
    {
        // AVAILABLE 源行带预占：在库 10、预占 4，请求搬运 8 —— 含已预占部分必须整行拒绝
        InventoryBalance source = balance(9001L, "AVAILABLE", "10", "4", "0");
        source.setAvailableQty(new BigDecimal("6"));
        when(balanceMapper.selectByIdForUpdate(9001L)).thenReturn(source);
        when(transactionMapper.selectCount(any())).thenReturn(0L);

        ServiceException ex = assertThrows(ServiceException.class, () -> postingService
                .postQcStatusTransition(qcCommand(qcLine(1, 9001L, "AVAILABLE", "HOLD", "8"))));

        assertTrue(ex.getMessage().contains("已预占/冻结"), ex.getMessage());
        assertTrue(ex.getMessage().contains("请先释放对应预占"), ex.getMessage());
        assertEquals(0, source.getOnHandQty().compareTo(new BigDecimal("10")));
        verify(balanceMapper, never()).updateById(any(InventoryBalance.class));
        verify(balanceMapper, never()).selectForUpdate(anyLong(), anyLong(), anyLong(), anyLong(), any(), any());
        verify(transactionMapper, never()).insert(any(InventoryTransaction.class));
    }

    @Test
    void qcTransitionBlocksMovementWhenTargetLedgerWouldGoNegative()
    {
        // 目标 AVAILABLE 行台账已失真（在库 1、预占 5）：搬运后 available 为负 → 断言拦截
        InventoryBalance source = balance(9001L, "IQC_PENDING", "3", "0", "0");
        InventoryBalance target = balance(9101L, "AVAILABLE", "1", "5", "0");
        target.setAvailableQty(new BigDecimal("-4"));
        when(balanceMapper.selectByIdForUpdate(9001L)).thenReturn(source);
        when(balanceMapper.selectForUpdate(eq(MATERIAL_ID), eq(WAREHOUSE_ID), eq(ZONE_ID), eq(LOCATION_ID),
                eq(""), eq("AVAILABLE"))).thenReturn(target);
        when(transactionMapper.selectCount(any())).thenReturn(0L);

        ServiceException ex = assertThrows(ServiceException.class, () -> postingService
                .postQcStatusTransition(qcCommand(qcLine(1, 9001L, "IQC_PENDING", "AVAILABLE", "3"))));

        assertTrue(ex.getMessage().contains("可用量将为负"), ex.getMessage());
        // 目标行不允许带负可用落库：IN 流水未写入（仅来源 OUT 一条，随事务整体回滚）
        verify(balanceMapper, never()).updateById(target);
        verify(transactionMapper, times(1)).insert(any(InventoryTransaction.class));
    }

    // ---------- BORY-12-0189：盘亏 / 红冲同源守卫 ----------

    @Test
    void countLossRejectedWhenFreezeGuardHitsActiveHold()
    {
        InventoryBalance balance = balance(9001L, "AVAILABLE", "10", "0", "0");
        balance.setAvailableQty(new BigDecimal("10"));
        stubWarehouse();
        when(balanceMapper.selectByIdForUpdate(9001L)).thenReturn(balance);
        when(transactionMapper.selectCount(any())).thenReturn(0L);
        // 守卫报错文案必须与当前被拦截动作对齐（BORY-12-0189）：盘亏通道不得输出"禁止预占或出库"
        doThrow(new ServiceException("物料[" + MATERIAL_CODE + "]存在生效中的质量冻结（冻结单：QH-1），禁止盘亏核销"))
                .when(freezeGuard).assertNotHeld(eq(MATERIAL_ID), any(), any(), anyLong(), anyLong(), eq("盘亏核销"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> postingService.postCountAdjust(countLoss("5", "2")));

        assertTrue(ex.getMessage().contains("质量冻结"), ex.getMessage());
        assertTrue(ex.getMessage().contains("禁止盘亏核销"), ex.getMessage());
        verify(balanceMapper, never()).updateById(any(InventoryBalance.class));
        verify(transactionMapper, never()).insert(any(InventoryTransaction.class));
    }

    @Test
    void countLossAllowsAvailableBalanceThroughWhitelist()
    {
        // 白名单放行：AVAILABLE 行盘亏核销 3 件应正常落账（守卫在位不等于全量拦截）
        InventoryBalance balance = balance(9001L, "AVAILABLE", "10", "0", "0");
        balance.setAvailableQty(new BigDecimal("10"));
        stubWarehouse();
        when(balanceMapper.selectByIdForUpdate(9001L)).thenReturn(balance);
        when(transactionMapper.selectCount(any())).thenReturn(0L);

        int written = postingService.postCountAdjust(countLoss("10", "7"));

        assertEquals(1, written);
        assertEquals(0, balance.getOnHandQty().compareTo(new BigDecimal("7")));
        verify(freezeGuard).assertNotHeld(eq(MATERIAL_ID), any(), any(), anyLong(), anyLong(), eq("盘亏核销"));
        verify(transactionMapper, times(1)).insert(any(InventoryTransaction.class));
        verify(balanceMapper, times(1)).updateById(balance);
    }

    @Test
    void countLossRejectsNonAvailableQuarantinedBalance()
    {
        // 隔离状态行按在库口径 effectiveAvailable 会全额放行，白名单必须在核销前拦截
        InventoryBalance balance = balance(9001L, "REJECTED", "10", "0", "0");
        stubWarehouse();
        when(balanceMapper.selectByIdForUpdate(9001L)).thenReturn(balance);
        when(transactionMapper.selectCount(any())).thenReturn(0L);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> postingService.postCountAdjust(countLoss("10", "0")));

        assertTrue(ex.getMessage().contains("库存状态[REJECTED]不允许盘亏核销"), ex.getMessage());
        assertTrue(ex.getMessage().contains("专用处置单据"), ex.getMessage());
        verify(balanceMapper, never()).updateById(any(InventoryBalance.class));
        verify(transactionMapper, never()).insert(any(InventoryTransaction.class));
    }

    @Test
    void reverseInboundRejectsQuarantinedBalance()
    {
        InventoryBalance balance = balance(9001L, "SCRAP", "5", "0", "0");
        when(balanceMapper.selectByIdForUpdate(9001L)).thenReturn(balance);
        stubOriginalTransactions("5");
        when(transactionMapper.selectCount(any())).thenReturn(0L);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> postingService.reverseInbound(7001L, "tester"));

        assertTrue(ex.getMessage().contains("库存状态[SCRAP]不允许入库红冲"), ex.getMessage());
        verify(balanceMapper, never()).updateById(any(InventoryBalance.class));
        verify(transactionMapper, never()).insert(any(InventoryTransaction.class));
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void reverseOutboundRejectedWhenFreezeGuardHitsActiveHold()
    {
        InventoryBalance balance = balance(9001L, "AVAILABLE", "0", "0", "0");
        balance.setAvailableQty(BigDecimal.ZERO);
        when(balanceMapper.selectByIdForUpdate(9001L)).thenReturn(balance);
        stubOriginalTransactions("5");
        when(transactionMapper.selectCount(any())).thenReturn(0L);
        // 出库红冲通道的冻结报错同样要落在本动作口径上
        doThrow(new ServiceException("物料[" + MATERIAL_CODE + "]存在生效中的质量冻结（冻结单：QH-2），禁止出库红冲"))
                .when(freezeGuard).assertNotHeld(eq(MATERIAL_ID), any(), any(), anyLong(), anyLong(), eq("出库红冲"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> postingService.reverseOutbound(7002L, "tester"));

        assertTrue(ex.getMessage().contains("质量冻结"), ex.getMessage());
        assertTrue(ex.getMessage().contains("禁止出库红冲"), ex.getMessage());
        verify(balanceMapper, never()).updateById(any(InventoryBalance.class));
        verify(transactionMapper, never()).insert(any(InventoryTransaction.class));
    }

    @Test
    void reverseOutboundAllowsHoldBalanceViaCommandWhitelist()
    {
        // 命令级显式白名单（委外不良退修 HOLD 出库）红冲回补必须放行，守卫不等于误杀
        InventoryBalance balance = balance(9001L, "HOLD", "0", "0", "0");
        when(balanceMapper.selectByIdForUpdate(9001L)).thenReturn(balance);
        when(balanceMapper.claimBalanceVersion(anyLong(), anyInt())).thenReturn(1);
        stubOriginalTransactions("5");
        when(transactionMapper.selectCount(any())).thenReturn(0L);

        int written = postingService.reverseOutbound(7004L, "tester");

        assertEquals(1, written);
        assertEquals(0, balance.getOnHandQty().compareTo(new BigDecimal("5")));
        verify(balanceMapper).claimBalanceVersion(9001L, 0);
        verify(freezeGuard).assertNotHeld(eq(MATERIAL_ID), any(), any(), anyLong(), anyLong(), eq("出库红冲"));
        verify(transactionMapper, times(1)).insert(any(InventoryTransaction.class));
    }

    @Test
    void reverseInboundAllowsIqcPendingBalanceThroughWhitelist()
    {
        // 入库红冲白名单 = AVAILABLE + IQC_PENDING：待检正常落位行冲回应放行
        InventoryBalance balance = balance(9001L, "IQC_PENDING", "8", "0", "0");
        when(balanceMapper.selectByIdForUpdate(9001L)).thenReturn(balance);
        when(balanceMapper.claimBalanceVersion(anyLong(), anyInt())).thenReturn(1);
        stubOriginalTransactions("5");
        when(transactionMapper.selectCount(any())).thenReturn(0L);

        int written = postingService.reverseInbound(7005L, "tester");

        assertEquals(1, written);
        assertEquals(0, balance.getOnHandQty().compareTo(new BigDecimal("3")));
        verify(balanceMapper).claimBalanceVersion(9001L, 0);
        verify(freezeGuard).assertNotHeld(eq(MATERIAL_ID), any(), any(), anyLong(), anyLong(), eq("入库红冲"));
        verify(transactionMapper, times(1)).insert(any(InventoryTransaction.class));
        verify(eventPublisher, times(1)).publishEvent(any(com.bory.common.event.BusinessDocumentPostedEvent.class));
    }

    @Test
    void reverseOutboundRejectsQuarantinedBalance()
    {
        InventoryBalance balance = balance(9001L, "REJECTED", "0", "0", "0");
        when(balanceMapper.selectByIdForUpdate(9001L)).thenReturn(balance);
        stubOriginalTransactions("5");
        when(transactionMapper.selectCount(any())).thenReturn(0L);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> postingService.reverseOutbound(7003L, "tester"));

        assertTrue(ex.getMessage().contains("库存状态[REJECTED]不允许出库红冲"), ex.getMessage());
        verify(balanceMapper, never()).updateById(any(InventoryBalance.class));
    }

    // ---------- 组装 ----------

    private void stubWarehouse()
    {
        Site site = new Site();
        site.setId(WAREHOUSE_ID);
        site.setSiteName("测试仓库");
        site.setNodePath("/100/");
        site.setStatus("ENABLED");
        when(siteMapper.selectById(WAREHOUSE_ID)).thenReturn(site);
    }

    private void stubOriginalTransactions(String qty)
    {
        InventoryTransaction tx = new InventoryTransaction();
        tx.setTxNo("TX-ORIG-1");
        tx.setBalanceId(9001L);
        tx.setMaterialId(MATERIAL_ID);
        tx.setMaterialCode(MATERIAL_CODE);
        tx.setChangeQty(new BigDecimal(qty));
        tx.setUnitCost(new BigDecimal("2"));
        tx.setDocType("PURCHASE_RECEIPT");
        tx.setDocId(7001L);
        tx.setDocNo("PR-2026-001");
        tx.setDirection("IN");
        when(transactionMapper.selectList(any())).thenReturn(List.of(tx));
    }

    private static QcTransitionCommand qcCommand(QcTransitionLine... lines)
    {
        QcTransitionCommand command = new QcTransitionCommand();
        command.setInspId(5001L);
        command.setInspNo("QC-2026-001");
        command.setEventKey("evt-1");
        command.setOperator("tester");
        command.setLines(new ArrayList<>(List.of(lines)));
        return command;
    }

    private static QcTransitionLine qcLine(int lineNo, Long sourceId, String from, String to, String qty)
    {
        QcTransitionLine line = new QcTransitionLine();
        line.setLineNo(lineNo);
        line.setSourceBalanceId(sourceId);
        line.setFromStatus(from);
        line.setToStatus(to);
        line.setQty(new BigDecimal(qty));
        return line;
    }

    private static CountAdjustCommand countLoss(String bookQty, String actualQty)
    {
        CountAdjustLine line = new CountAdjustLine();
        line.setLineNo(10);
        line.setBalanceId(9001L);
        line.setMaterialId(MATERIAL_ID);
        line.setMaterialCode(MATERIAL_CODE);
        line.setBaseUom("件");
        line.setBookQty(new BigDecimal(bookQty));
        line.setActualQty(new BigDecimal(actualQty));
        line.setUnitCost(new BigDecimal("2"));
        CountAdjustCommand command = new CountAdjustCommand();
        command.setDocId(8001L);
        command.setDocNo("PD-2026-001");
        command.setWarehouseSiteId(WAREHOUSE_ID);
        command.setOperator("tester");
        command.setLines(new ArrayList<>(List.of(line)));
        return command;
    }

    private static InventoryBalance balance(Long id, String status, String onHand, String reserved, String frozen)
    {
        InventoryBalance balance = new InventoryBalance();
        balance.setId(id);
        balance.setMaterialId(MATERIAL_ID);
        balance.setMaterialCode(MATERIAL_CODE);
        balance.setMaterialName("QC 搬运测试物料");
        balance.setBaseUom("件");
        balance.setWarehouseSiteId(WAREHOUSE_ID);
        balance.setZoneSiteId(ZONE_ID);
        balance.setLocationSiteId(LOCATION_ID);
        balance.setLotNo("");
        balance.setStockStatus(status);
        balance.setOnHandQty(new BigDecimal(onHand));
        balance.setReservedQty(new BigDecimal(reserved));
        balance.setFrozenQty(new BigDecimal(frozen));
        balance.setAvailableQty(new BigDecimal(onHand).subtract(new BigDecimal(reserved))
                .subtract(new BigDecimal(frozen)));
        balance.setUnitCost(new BigDecimal("2"));
        balance.setVersion(0);
        return balance;
    }
}
