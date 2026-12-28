package com.bory.inventory.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.event.BusinessDocumentPostedEvent;
import com.bory.common.exception.ServiceException;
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
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

/**
 * B9 批 8（BORY-12-0161）：入库红冲泛化到 STOCK_RECEIPT。
 * <p>
 * 关键契约：① 新增三参重载按 (docType, docId) 精确取原始入库流水，两参旧签名
 * 行为对采购收货逐字不变；② 跨单据类型隔离——同一 docId 下另一类型的流水绝不参与
 * 冲销（查询谓词必须携带 docType，测试用内存流水库按谓词参数过滤模拟）；
 * ③ 红字 OUT 成本沿用原始入库流水单价，并按移动加权口径回退剩余余额单位成本；
 * ④ 幂等键 REVERSE:原流水号 使重放不产生第二笔红字（新旧两条路径都验）；
 * ⑤ 批 7 守卫（冻结 + 状态白名单 + 可用量口径）对 STOCK_RECEIPT 路径同样生效。
 * 纯 Mockito，不启 Spring 上下文。
 * </p>
 */
@ExtendWith(MockitoExtension.class)
class InventoryPostingReverseInboundDocTypeTest
{
    private static final Long WAREHOUSE_ID = 100L;
    private static final Long ZONE_ID = 110L;
    private static final Long LOCATION_ID = 111L;
    private static final Long MATERIAL_ID = 7001L;
    private static final String MATERIAL_CODE = "MAT-RV-1";
    /** 采购收货与仓库入库故意使用同一个 docId，专测跨类型隔离 */
    private static final Long SHARED_DOC_ID = 900L;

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

    // ---------- ① STOCK_RECEIPT 红冲主路径 ----------

    @Test
    @SuppressWarnings("unchecked")
    void stockReceiptReverseWritesRedOutTxRollingBackBalance()
    {
        InventoryTransaction original = inTx("TX-R-IN-1", "STOCK_RECEIPT", "5", "2");
        when(transactionMapper.selectList(any())).thenReturn(List.of(original));
        when(transactionMapper.selectCount(any())).thenReturn(0L);
        InventoryBalance balance = balance("8", "3", "0", "9.9");
        when(balanceMapper.selectByIdForUpdate(8801L)).thenReturn(balance);
        when(balanceMapper.claimBalanceVersion(anyLong(), anyInt())).thenReturn(1);

        int written = postingService.reverseInbound("STOCK_RECEIPT", SHARED_DOC_ID, "tester");

        assertEquals(1, written);
        // 余额回退：在库 8-5=3，可用量按 AVAILABLE 口径重算 3-3-0=0
        assertEquals(0, balance.getOnHandQty().compareTo(new BigDecimal("3")));
        assertEquals(0, balance.getAvailableQty().compareTo(BigDecimal.ZERO));
        verify(balanceMapper, times(1)).claimBalanceVersion(8801L, 0);
        assertEquals(1, balance.getVersion());
        verify(balanceMapper, times(1)).updateById(balance);

        ArgumentCaptor<Wrapper<InventoryTransaction>> queryCaptor = ArgumentCaptor.forClass(Wrapper.class);
        verify(transactionMapper).selectList(queryCaptor.capture());
        LambdaQueryWrapper<InventoryTransaction> query =
                (LambdaQueryWrapper<InventoryTransaction>) queryCaptor.getValue();
        // MP 的谓词参数在 SQL 段求值时才物化，先触发再断言
        assertTrue(query.getSqlSegment().contains("doc_type"));
        assertTrue(query.getParamNameValuePairs().containsValue("STOCK_RECEIPT"),
                "取原始流水必须按传入单据类型过滤：" + query.getParamNameValuePairs());
        assertTrue(query.getParamNameValuePairs().containsValue(SHARED_DOC_ID));

        ArgumentCaptor<InventoryTransaction> txCaptor = ArgumentCaptor.forClass(InventoryTransaction.class);
        verify(transactionMapper, times(1)).insert(txCaptor.capture());
        InventoryTransaction red = txCaptor.getValue();
        assertEquals("OUT", red.getDirection());
        assertEquals("REVERSAL", red.getBizType());
        assertEquals("STOCK_RECEIPT", red.getDocType());
        assertEquals(SHARED_DOC_ID, red.getDocId());
        assertEquals("REVERSE:TX-R-IN-1", red.getIdempotentKey());
        assertEquals(0, red.getChangeQty().compareTo(new BigDecimal("5")));
        assertEquals(0, red.getBeforeQty().compareTo(new BigDecimal("8")));
        assertEquals(0, red.getAfterQty().compareTo(new BigDecimal("3")));

        ArgumentCaptor<BusinessDocumentPostedEvent> eventCaptor =
                ArgumentCaptor.forClass(BusinessDocumentPostedEvent.class);
        verify(eventPublisher, times(1)).publishEvent(eventCaptor.capture());
        assertEquals("STOCK_RECEIPT:REVERSE", eventCaptor.getValue().getSourceType());
        assertEquals(new BigDecimal("10.00"), eventCaptor.getValue().getVariables().get("outAmount"));
    }

    // ---------- ② 跨单据类型隔离（本修复的关键安全断言） ----------

    @Test
    void sameDocIdNeverMatchesOtherDocTypeTransactions()
    {
        // 内存流水库：同 docId=900 各有一笔 PURCHASE_RECEIPT / STOCK_RECEIPT 入库流水，
        // selectList 按查询参数里的 docType 过滤，模拟数据库谓词命中
        InventoryTransaction purchaseTx = inTx("TX-P-1", "PURCHASE_RECEIPT", "4", "3");
        InventoryTransaction receiptTx = inTx("TX-R-1", "STOCK_RECEIPT", "5", "2");
        List<InventoryTransaction> store = new ArrayList<>(List.of(purchaseTx, receiptTx));
        when(transactionMapper.selectList(any())).thenAnswer(invocation -> {
            LambdaQueryWrapper<InventoryTransaction> wrapper = invocation.getArgument(0);
            wrapper.getSqlSegment(); // 触发 MP 谓词参数物化
            Object docType = wrapper.getParamNameValuePairs().values().stream()
                    .filter(v -> "PURCHASE_RECEIPT".equals(v) || "STOCK_RECEIPT".equals(v))
                    .findFirst()
                    .orElse(null);
            List<InventoryTransaction> hits = new ArrayList<>();
            for (InventoryTransaction tx : store)
            {
                if (tx.getDocType().equals(docType) && SHARED_DOC_ID.equals(tx.getDocId())
                        && "IN".equals(tx.getDirection()) && !"REVERSAL".equals(tx.getBizType()))
                {
                    hits.add(tx);
                }
            }
            return hits;
        });
        when(transactionMapper.selectCount(any())).thenReturn(0L);
        when(balanceMapper.selectByIdForUpdate(8801L)).thenReturn(balance("12", "0", "0", "2"));
        when(balanceMapper.claimBalanceVersion(anyLong(), anyInt())).thenReturn(1);

        assertEquals(1, postingService.reverseInbound("STOCK_RECEIPT", SHARED_DOC_ID, "tester"));

        ArgumentCaptor<InventoryTransaction> txCaptor = ArgumentCaptor.forClass(InventoryTransaction.class);
        verify(transactionMapper, times(1)).insert(txCaptor.capture());
        InventoryTransaction red = txCaptor.getValue();
        assertEquals("TX-R-1", red.getIdempotentKey().substring("REVERSE:".length()));
        assertEquals("STOCK_RECEIPT", red.getDocType());
        // 只冲了 STOCK_RECEIPT 的 5，采购收货的 4 分毫未动（若跨类型误命中会先冲两条或错扣）
        assertEquals(0, red.getChangeQty().compareTo(new BigDecimal("5")));
    }

    @Test
    @SuppressWarnings("unchecked")
    void legacyTwoArgPathStillPinsPurchaseReceiptDocType()
    {
        // 谓词命中模拟：查询参数里没有 PURCHASE_RECEIPT 就返回空——回归验证旧签名
        // 依旧硬绑定采购收货类型，绝不因泛化而放宽成跨类型匹配
        when(transactionMapper.selectList(any())).thenAnswer(invocation -> {
            LambdaQueryWrapper<InventoryTransaction> wrapper = invocation.getArgument(0);
            wrapper.getSqlSegment(); // 触发 MP 谓词参数物化
            return wrapper.getParamNameValuePairs().containsValue("PURCHASE_RECEIPT")
                    ? List.of(inTx("TX-P-1", "PURCHASE_RECEIPT", "5", "2"))
                    : List.of();
        });
        when(transactionMapper.selectCount(any())).thenReturn(0L);
        InventoryBalance balance = balance("8", "0", "0", "2");
        when(balanceMapper.selectByIdForUpdate(8801L)).thenReturn(balance);
        when(balanceMapper.claimBalanceVersion(anyLong(), anyInt())).thenReturn(1);

        assertEquals(1, postingService.reverseInbound(SHARED_DOC_ID, "tester"));

        ArgumentCaptor<Wrapper<InventoryTransaction>> queryCaptor = ArgumentCaptor.forClass(Wrapper.class);
        verify(transactionMapper).selectList(queryCaptor.capture());
        LambdaQueryWrapper<InventoryTransaction> query =
                (LambdaQueryWrapper<InventoryTransaction>) queryCaptor.getValue();
        assertTrue(query.getParamNameValuePairs().containsValue("PURCHASE_RECEIPT"));
        assertFalse(query.getParamNameValuePairs().containsValue("STOCK_RECEIPT"),
                "两参旧签名不得被改成猜类型或跨类型：" + query.getParamNameValuePairs());

        ArgumentCaptor<InventoryTransaction> txCaptor = ArgumentCaptor.forClass(InventoryTransaction.class);
        verify(transactionMapper).insert(txCaptor.capture());
        assertEquals("PURCHASE_RECEIPT", txCaptor.getValue().getDocType());
        assertEquals("REVERSE:TX-P-1", txCaptor.getValue().getIdempotentKey());
    }

    @Test
    void unsupportedDocTypeIsRejectedWithoutAnyLedgerAccess()
    {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> postingService.reverseInbound("SALES_OUT", SHARED_DOC_ID, "tester"));

        assertTrue(ex.getMessage().contains("入库红冲"), ex.getMessage());
        verify(transactionMapper, never()).selectList(any());
        verify(balanceMapper, never()).selectByIdForUpdate(anyLong());
        verify(transactionMapper, never()).insert(any(InventoryTransaction.class));
        verify(eventPublisher, never()).publishEvent(any());
    }

    // ---------- ③ 红字成本口径：原始入库流水单价，而非余额现价 ----------

    @Test
    void redTxCostFollowsOriginalInboundUnitCostAndRollsBackRemainingCost()
    {
        InventoryTransaction original = inTx("TX-R-COST", "STOCK_RECEIPT", "5", "2");
        when(transactionMapper.selectList(any())).thenReturn(List.of(original));
        when(transactionMapper.selectCount(any())).thenReturn(0L);
        // 余额移动加权后的现价 6 与原始入库单价 2 故意不同：
        // 剩余价值 = 10 × 6 - 5 × 2 = 50，剩余 5 件，回退后单价应为 10
        InventoryBalance balance = balance("10", "0", "0", "6");
        when(balanceMapper.selectByIdForUpdate(8801L)).thenReturn(balance);
        when(balanceMapper.claimBalanceVersion(anyLong(), anyInt())).thenReturn(1);

        postingService.reverseInbound("STOCK_RECEIPT", SHARED_DOC_ID, "tester");

        ArgumentCaptor<InventoryTransaction> txCaptor = ArgumentCaptor.forClass(InventoryTransaction.class);
        verify(transactionMapper).insert(txCaptor.capture());
        InventoryTransaction red = txCaptor.getValue();
        assertEquals(0, red.getUnitCost().compareTo(new BigDecimal("2")));
        assertEquals(new BigDecimal("10.00"), red.getChangeAmount());
        assertEquals(0, balance.getUnitCost().compareTo(new BigDecimal("10.000000")),
                "入库红冲必须同步回退剩余余额单位成本，防止数量平了金额仍挂账");
    }

    @Test
    void partialInboundReverseKeepsCostValueBalanced()
    {
        InventoryTransaction original = inTx("TX-R-PART", "STOCK_RECEIPT", "3", "4");
        when(transactionMapper.selectList(any())).thenReturn(List.of(original));
        when(transactionMapper.selectCount(any())).thenReturn(0L);
        InventoryBalance balance = balance("8", "0", "0", "5");
        when(balanceMapper.selectByIdForUpdate(8801L)).thenReturn(balance);
        when(balanceMapper.claimBalanceVersion(anyLong(), anyInt())).thenReturn(1);

        postingService.reverseInbound("STOCK_RECEIPT", SHARED_DOC_ID, "tester");

        // 8 × 5 = 40，冲回 3 × 4 = 12，剩余 5 件价值 28 -> 5.6
        assertEquals(0, balance.getOnHandQty().compareTo(new BigDecimal("5")));
        assertEquals(0, balance.getUnitCost().compareTo(new BigDecimal("5.600000")));
    }

    @Test
    void fullInboundReverseResetsUnitCostToZero()
    {
        InventoryTransaction original = inTx("TX-R-FULL", "STOCK_RECEIPT", "5", "2");
        when(transactionMapper.selectList(any())).thenReturn(List.of(original));
        when(transactionMapper.selectCount(any())).thenReturn(0L);
        InventoryBalance balance = balance("5", "0", "0", "2");
        when(balanceMapper.selectByIdForUpdate(8801L)).thenReturn(balance);
        when(balanceMapper.claimBalanceVersion(anyLong(), anyInt())).thenReturn(1);

        postingService.reverseInbound("STOCK_RECEIPT", SHARED_DOC_ID, "tester");

        assertEquals(0, balance.getOnHandQty().compareTo(BigDecimal.ZERO));
        assertEquals(0, balance.getUnitCost().compareTo(BigDecimal.ZERO.setScale(6)));
    }

    @Test
    void batchSplitInboundReverseRollsBackEachBalanceIndependently()
    {
        InventoryTransaction first = inTx("TX-R-LOT-1", "STOCK_RECEIPT", "4", "2");
        first.setLotNo("LOT-A");
        InventoryTransaction second = inTx("TX-R-LOT-2", "STOCK_RECEIPT", "2", "6");
        second.setBalanceId(8802L);
        second.setLotNo("LOT-B");
        when(transactionMapper.selectList(any())).thenReturn(List.of(first, second));
        when(transactionMapper.selectCount(any())).thenReturn(0L);

        InventoryBalance lotA = balance("10", "0", "0", "4");
        lotA.setLotNo("LOT-A");
        InventoryBalance lotB = balance("6", "0", "0", "8");
        lotB.setId(8802L);
        lotB.setLotNo("LOT-B");
        when(balanceMapper.selectByIdForUpdate(8801L)).thenReturn(lotA);
        when(balanceMapper.selectByIdForUpdate(8802L)).thenReturn(lotB);
        when(balanceMapper.claimBalanceVersion(anyLong(), anyInt())).thenReturn(1);

        assertEquals(2, postingService.reverseInbound("STOCK_RECEIPT", SHARED_DOC_ID, "tester"));

        // LOT-A: (10×4 - 4×2) / 6 = 32/6 = 5.333333；LOT-B: (6×8 - 2×6) / 4 = 9
        assertEquals(0, lotA.getOnHandQty().compareTo(new BigDecimal("6")));
        assertEquals(0, lotA.getUnitCost().compareTo(new BigDecimal("5.333333")));
        assertEquals(0, lotB.getOnHandQty().compareTo(new BigDecimal("4")));
        assertEquals(0, lotB.getUnitCost().compareTo(new BigDecimal("9.000000")));
        verify(balanceMapper, times(1)).updateById(lotA);
        verify(balanceMapper, times(1)).updateById(lotB);
    }

    // ---------- ④ 幂等重放：既有 + 新增两条路径都只写一次红字 ----------

    @Test
    void stockReceiptReplayWritesSingleRedTx()
    {
        InventoryTransaction original = inTx("TX-R-IDEM", "STOCK_RECEIPT", "5", "2");
        when(transactionMapper.selectList(any())).thenReturn(List.of(original));
        when(transactionMapper.selectCount(any())).thenReturn(0L, 1L);
        when(balanceMapper.selectByIdForUpdate(8801L)).thenReturn(balance("8", "0", "0", "2"));
        when(balanceMapper.claimBalanceVersion(anyLong(), anyInt())).thenReturn(1);

        assertEquals(1, postingService.reverseInbound("STOCK_RECEIPT", SHARED_DOC_ID, "tester"));
        assertEquals(0, postingService.reverseInbound("STOCK_RECEIPT", SHARED_DOC_ID, "tester"));

        verify(balanceMapper, times(1)).claimBalanceVersion(8801L, 0);
        verify(transactionMapper, times(1)).insert(any(InventoryTransaction.class));
        verify(balanceMapper, times(1)).updateById(any(InventoryBalance.class));
        verify(eventPublisher, times(1)).publishEvent(any(BusinessDocumentPostedEvent.class));
    }

    @Test
    void purchaseReplayStillWritesSingleRedTx()
    {
        InventoryTransaction original = inTx("TX-P-IDEM", "PURCHASE_RECEIPT", "5", "2");
        when(transactionMapper.selectList(any())).thenReturn(List.of(original));
        when(transactionMapper.selectCount(any())).thenReturn(0L, 1L);
        when(balanceMapper.selectByIdForUpdate(8801L)).thenReturn(balance("8", "0", "0", "2"));
        when(balanceMapper.claimBalanceVersion(anyLong(), anyInt())).thenReturn(1);

        assertEquals(1, postingService.reverseInbound(SHARED_DOC_ID, "tester"));
        assertEquals(0, postingService.reverseInbound(SHARED_DOC_ID, "tester"));

        verify(balanceMapper, times(1)).claimBalanceVersion(8801L, 0);
        verify(transactionMapper, times(1)).insert(any(InventoryTransaction.class));
        verify(eventPublisher, times(1)).publishEvent(any(BusinessDocumentPostedEvent.class));
    }

    // ---------- ⑤ 批 7 守卫对 STOCK_RECEIPT 路径同样生效 ----------

    @Test
    void stockReceiptReverseRejectsQuarantinedBalance()
    {
        // 原批次已被质量处置搬走到 SCRAP：不在入库红冲白名单（AVAILABLE/IQC_PENDING）内，必须拒绝
        InventoryTransaction original = inTx("TX-R-QC", "STOCK_RECEIPT", "5", "2");
        when(transactionMapper.selectList(any())).thenReturn(List.of(original));
        when(transactionMapper.selectCount(any())).thenReturn(0L);
        InventoryBalance quarantined = balance("5", "0", "0", "2");
        quarantined.setStockStatus("SCRAP");
        when(balanceMapper.selectByIdForUpdate(8801L)).thenReturn(quarantined);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> postingService.reverseInbound("STOCK_RECEIPT", SHARED_DOC_ID, "tester"));

        assertTrue(ex.getMessage().contains("库存状态[SCRAP]不允许入库红冲"), ex.getMessage());
        assertTrue(ex.getMessage().contains("专用处置单据"), ex.getMessage());
        verify(balanceMapper, never()).updateById(any(InventoryBalance.class));
        verify(transactionMapper, never()).insert(any(InventoryTransaction.class));
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void stockReceiptReverseBlockedByActiveFreeze()
    {
        InventoryTransaction original = inTx("TX-R-FRZ", "STOCK_RECEIPT", "5", "2");
        when(transactionMapper.selectList(any())).thenReturn(List.of(original));
        when(transactionMapper.selectCount(any())).thenReturn(0L);
        when(balanceMapper.selectByIdForUpdate(8801L)).thenReturn(balance("8", "0", "0", "2"));
        org.mockito.Mockito.doThrow(new ServiceException("物料[" + MATERIAL_CODE
                        + "]存在生效中的质量冻结（冻结单：QH-9），禁止入库红冲"))
                .when(freezeGuard).assertNotHeld(any(), any(), any(), any(), any(),
                        org.mockito.ArgumentMatchers.eq("入库红冲"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> postingService.reverseInbound("STOCK_RECEIPT", SHARED_DOC_ID, "tester"));

        assertTrue(ex.getMessage().contains("质量冻结"), ex.getMessage());
        assertTrue(ex.getMessage().contains("禁止入库红冲"), ex.getMessage());
        verify(balanceMapper, never()).updateById(any(InventoryBalance.class));
        verify(transactionMapper, never()).insert(any(InventoryTransaction.class));
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void stockReceiptReverseRejectsWhenReservedOccupiesStock()
    {
        // AVAILABLE 行在库 8、预占 5：红冲 5 后仅剩 3 可用？不——可用 3 < 5 必须整行拒绝
        InventoryTransaction original = inTx("TX-R-RES", "STOCK_RECEIPT", "5", "2");
        when(transactionMapper.selectList(any())).thenReturn(List.of(original));
        when(transactionMapper.selectCount(any())).thenReturn(0L);
        InventoryBalance balance = balance("8", "5", "0", "2");
        when(balanceMapper.selectByIdForUpdate(8801L)).thenReturn(balance);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> postingService.reverseInbound("STOCK_RECEIPT", SHARED_DOC_ID, "tester"));

        assertTrue(ex.getMessage().contains("结存不足无法冲销"), ex.getMessage());
        verify(balanceMapper, never()).updateById(any(InventoryBalance.class));
        verify(transactionMapper, never()).insert(any(InventoryTransaction.class));
        verify(eventPublisher, never()).publishEvent(any());
    }

    // ---------- 组装 ----------

    private static InventoryTransaction inTx(String txNo, String docType, String qty, String unitCost)
    {
        InventoryTransaction tx = new InventoryTransaction();
        tx.setTxNo(txNo);
        tx.setBalanceId(8801L);
        tx.setMaterialId(MATERIAL_ID);
        tx.setMaterialCode(MATERIAL_CODE);
        tx.setDirection("IN");
        tx.setBizType("RECEIPT");
        tx.setDocType(docType);
        tx.setDocId(SHARED_DOC_ID);
        tx.setDocNo("RK-2026-001");
        tx.setChangeQty(new BigDecimal(qty));
        tx.setUnitCost(new BigDecimal(unitCost));
        return tx;
    }

    private static InventoryBalance balance(String onHand, String reserved, String frozen, String unitCost)
    {
        InventoryBalance balance = new InventoryBalance();
        balance.setId(8801L);
        balance.setMaterialId(MATERIAL_ID);
        balance.setMaterialCode(MATERIAL_CODE);
        balance.setMaterialName("红冲测试物料");
        balance.setBaseUom("件");
        balance.setWarehouseSiteId(WAREHOUSE_ID);
        balance.setZoneSiteId(ZONE_ID);
        balance.setLocationSiteId(LOCATION_ID);
        balance.setLotNo("");
        balance.setStockStatus("AVAILABLE");
        balance.setOnHandQty(new BigDecimal(onHand));
        balance.setReservedQty(new BigDecimal(reserved));
        balance.setFrozenQty(new BigDecimal(frozen));
        balance.setAvailableQty(new BigDecimal(onHand).subtract(new BigDecimal(reserved))
                .subtract(new BigDecimal(frozen)));
        balance.setUnitCost(new BigDecimal(unitCost));
        balance.setVersion(0);
        return balance;
    }
}
