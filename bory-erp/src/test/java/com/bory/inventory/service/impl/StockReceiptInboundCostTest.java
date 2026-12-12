package com.bory.inventory.service.impl;

import java.lang.reflect.Constructor;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.inventory.domain.InventoryBalance;
import com.bory.inventory.domain.InventoryTransaction;
import com.bory.inventory.domain.StockReceipt;
import com.bory.inventory.domain.StockReceiptItem;
import com.bory.inventory.domain.dto.InboundCommand;
import com.bory.inventory.domain.dto.InboundLine;
import com.bory.inventory.integration.InventoryFreezeGuard;
import com.bory.inventory.mapper.InventoryBalanceMapper;
import com.bory.inventory.mapper.InventoryLotMapper;
import com.bory.inventory.mapper.InventoryReservationMapper;
import com.bory.inventory.mapper.InventoryTransactionMapper;
import com.bory.inventory.mapper.StockReceiptItemMapper;
import com.bory.inventory.mapper.StockReceiptMapper;
import com.bory.inventory.service.IInventoryPostingService;
import com.bory.material.domain.Material;
import com.bory.material.service.MaterialInfoFiller;
import com.bory.site.domain.Site;
import com.bory.site.mapper.SiteMapper;
import com.bory.system.service.IBusinessCodeService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.context.ApplicationEventPublisher;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * BORY-12-0117 成本口径用例（其它/生产入库通道）：
 * 入库单明细 unitPriceTaxExcl 必须原样翻译为 InboundLine.unitCost；
 * 未带单价时引擎 resolveInboundCost 沿用余额现有成本（不把成本冲成 0），
 * 带单价时按移动加权并入余额成本并落流水——该链路是完工入库
 * （completeMo，成本口径待业务裁定后接入）与退料/其他入库共用的唯一取价通道，
 * 本测试锁定引擎侧与单据侧口径，裁定后 completeMo 只需填价、链路零改动。
 * 纯 Mockito，不启 Spring 上下文；库存引擎用真实实例只读复用。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class StockReceiptInboundCostTest
{
    private static final Long RECEIPT_ID = 5001L;
    private static final Long MATERIAL_ID = 100L;
    private static final Long BASE_UNIT_ID = 500L;
    private static final Long WAREHOUSE_ID = 400L;
    private static final Long ZONE_ID = 200L;
    private static final Long LOCATION_ID = 300L;
    private static final String OPERATOR = "tester";

    @Mock
    private StockReceiptMapper receiptMapper;
    @Mock
    private StockReceiptItemMapper receiptItemMapper;
    @Mock
    private MaterialInfoFiller materialInfoFiller;
    @Mock
    private SiteMapper siteMapper;
    @Mock
    private IInventoryPostingService postingService;

    @InjectMocks
    private StockReceiptServiceImpl receiptService;

    @BeforeAll
    static void initTableInfo()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, InventoryTransaction.class);
    }

    @BeforeEach
    void setUp()
    {
        when(receiptMapper.selectByIdForUpdate(RECEIPT_ID)).thenReturn(auditedReceipt());
        when(materialInfoFiller.loadMaterials(any())).thenReturn(Map.of(MATERIAL_ID, material()));
        when(materialInfoFiller.loadUnitNames(any())).thenReturn(Map.of(BASE_UNIT_ID, "PCS"));
        when(siteMapper.selectById(WAREHOUSE_ID)).thenReturn(site(WAREHOUSE_ID, "/400/", null));
        when(siteMapper.selectById(ZONE_ID)).thenReturn(site(ZONE_ID, "/400/200/", WAREHOUSE_ID));
        when(siteMapper.selectById(LOCATION_ID)).thenReturn(site(LOCATION_ID, "/400/200/300/", ZONE_ID));
    }

    // ---------- 单据侧：unitPriceTaxExcl → InboundLine.unitCost ----------

    @Test
    void pricedItemTransitsUnitCostToInboundLine()
    {
        stubItems(item(new BigDecimal("12.500000")));

        receiptService.postReceipt(RECEIPT_ID, null, OPERATOR);

        InboundLine line = capturePostedLine();
        assertEquals(0, line.getUnitCost().compareTo(new BigDecimal("12.500000")),
                "明细单价必须原样传入台账引擎，不得在中途被丢弃");
        assertEquals(0, line.getQty().compareTo(new BigDecimal("8")), "数量取换算后基本单位量");
    }

    @Test
    void unpricedItemTransitsNullUnitCostWithoutFabricating()
    {
        stubItems(item(null));

        receiptService.postReceipt(RECEIPT_ID, null, OPERATOR);

        InboundLine line = capturePostedLine();
        assertEquals(null, line.getUnitCost(), "无单价行保持空价，由引擎按余额口径兜底，绝不伪造成本");
    }

    // ---------- 引擎侧：resolveInboundCost 口径（真实引擎只读复用） ----------

    @Test
    void engineKeepsBalanceCostWhenLineCarriesNoPrice()
    {
        InventoryPostingHarness harness = newEngineHarness(balance("10", "5"));

        // 新单余额已有成本 5，行上无价/0 价：完工口径裁定前的过渡语义 = 沿用余额成本、不冲 0
        harness.postLine(null);
        harness.postLine(BigDecimal.ZERO);

        InventoryBalance balance = harness.balance();
        assertEquals(0, balance.getUnitCost().compareTo(new BigDecimal("5")),
                "无单价入库不得把余额成本冲成 0，实际 " + balance.getUnitCost());
        List<InventoryTransaction> txs = harness.transactions();
        assertEquals(2, txs.size());
        for (InventoryTransaction tx : txs)
        {
            assertEquals(0, tx.getUnitCost().compareTo(new BigDecimal("5")), "流水单价应沿用余额成本");
            assertEquals(0, tx.getChangeAmount().compareTo(new BigDecimal("50.00")), "流水金额 = 数量 × 单价");
        }
        // 两次各入 10：10（存量）+ 10 + 10 = 30
        assertEquals(0, balance.getOnHandQty().compareTo(new BigDecimal("30")), "两次入库数量照常累计");
    }

    @Test
    void engineWeightsBalanceWithTransitedProductionCost()
    {
        InventoryPostingHarness harness = newEngineHarness(balance("10", "5"));

        // 裁定后 completeMo 填生产成本即走此口径：(10×5 + 10×15) ÷ 20 = 10.000000
        harness.postLine(new BigDecimal("15"));

        assertEquals(0, harness.balance().getUnitCost().compareTo(new BigDecimal("10")),
                "带生产成本入库必须按移动加权并入余额成本");
        InventoryTransaction tx = harness.transactions().get(0);
        assertEquals(0, tx.getUnitCost().compareTo(new BigDecimal("15")));
        assertEquals(0, tx.getChangeAmount().compareTo(new BigDecimal("150.00")));
    }

    // ---------- 组装 ----------

    private void stubItems(StockReceiptItem... items)
    {
        when(receiptItemMapper.selectList(any())).thenReturn(new ArrayList<>(List.of(items)));
    }

    private InboundLine capturePostedLine()
    {
        ArgumentCaptor<InboundCommand> captor = ArgumentCaptor.forClass(InboundCommand.class);
        verify(postingService).postInbound(captor.capture());
        InboundCommand command = captor.getValue();
        assertEquals("STOCK_RECEIPT", command.getDocType());
        assertEquals("RECEIPT", command.getBizType());
        assertEquals(1, command.getLines().size());
        return command.getLines().get(0);
    }

    private StockReceipt auditedReceipt()
    {
        StockReceipt receipt = new StockReceipt();
        receipt.setId(RECEIPT_ID);
        receipt.setReceiptNo("SR-0117-1");
        receipt.setReceiptType("PRODUCTION");
        receipt.setDocStatus("AUDITED");
        receipt.setWarehouseSiteId(WAREHOUSE_ID);
        receipt.setReceiptDate(LocalDate.of(2026, 12, 13));
        return receipt;
    }

    private StockReceiptItem item(BigDecimal unitPriceTaxExcl)
    {
        StockReceiptItem item = new StockReceiptItem();
        item.setId(7001L);
        item.setReceiptId(RECEIPT_ID);
        item.setLineNo(1);
        item.setMaterialId(MATERIAL_ID);
        item.setInputQty(new BigDecimal("8"));
        item.setInputUom("PCS");
        item.setConversionRate(BigDecimal.ONE);
        item.setZoneSiteId(ZONE_ID);
        item.setLocationSiteId(LOCATION_ID);
        item.setIqcRequired(0);
        item.setUnitPriceTaxExcl(unitPriceTaxExcl);
        return item;
    }

    private Material material()
    {
        Material material = new Material();
        material.setId(MATERIAL_ID);
        material.setMaterialCode("M-0117");
        material.setMaterialName("0117 测试物料");
        material.setBaseUnitId(BASE_UNIT_ID);
        material.setStatus("0");
        material.setIsBatch("0");
        return material;
    }

    private Site site(Long id, String nodePath, Long parentId)
    {
        Site site = new Site();
        site.setId(id);
        site.setSiteName("site-" + id);
        site.setNodePath(nodePath);
        site.setParentId(parentId);
        site.setStatus("ENABLED");
        return site;
    }

    private static InventoryBalance balance(String onHand, String unitCost)
    {
        InventoryBalance balance = new InventoryBalance();
        balance.setId(9001L);
        balance.setMaterialId(MATERIAL_ID);
        balance.setMaterialCode("M-0117");
        balance.setBaseUom("PCS");
        balance.setWarehouseSiteId(WAREHOUSE_ID);
        balance.setZoneSiteId(ZONE_ID);
        balance.setLocationSiteId(LOCATION_ID);
        balance.setLotNo("");
        balance.setStockStatus("AVAILABLE");
        balance.setOnHandQty(new BigDecimal(onHand));
        balance.setReservedQty(BigDecimal.ZERO);
        balance.setFrozenQty(BigDecimal.ZERO);
        balance.setAvailableQty(new BigDecimal(onHand));
        balance.setUnitCost(new BigDecimal(unitCost));
        balance.setVersion(0);
        return balance;
    }

    /** 真实库存引擎 + 全 mock 三表：只验证成本口径，不触库 */
    private InventoryPostingHarness newEngineHarness(InventoryBalance balance)
    {
        InventoryLotMapper lotMapper = mock(InventoryLotMapper.class);
        InventoryBalanceMapper balanceMapper = mock(InventoryBalanceMapper.class);
        InventoryTransactionMapper transactionMapper = mock(InventoryTransactionMapper.class);
        SiteMapper engineSiteMapper = mock(SiteMapper.class);
        when(engineSiteMapper.selectById(WAREHOUSE_ID)).thenReturn(site(WAREHOUSE_ID, "/400/", null));
        when(engineSiteMapper.selectById(ZONE_ID)).thenReturn(site(ZONE_ID, "/400/200/", WAREHOUSE_ID));
        when(engineSiteMapper.selectById(LOCATION_ID)).thenReturn(site(LOCATION_ID, "/400/200/300/", ZONE_ID));
        when(transactionMapper.selectCount(any())).thenReturn(0L);
        when(balanceMapper.selectForUpdate(anyLong(), anyLong(), anyLong(), anyLong(), any(), any()))
                .thenReturn(balance);
        InventoryPostingServiceImpl engine = new InventoryPostingServiceImpl(lotMapper, balanceMapper,
                transactionMapper, mock(InventoryReservationMapper.class), engineSiteMapper,
                mock(IBusinessCodeService.class), mock(ApplicationEventPublisher.class),
                mock(InventoryFreezeGuard.class));
        return new InventoryPostingHarness(engine, balanceMapper, transactionMapper, balance);
    }

    private record InventoryPostingHarness(InventoryPostingServiceImpl engine,
            InventoryBalanceMapper balanceMapper, InventoryTransactionMapper transactionMapper,
            InventoryBalance balance)
    {
        void postLine(BigDecimal unitCost)
        {
            InboundCommand command = new InboundCommand();
            command.setDocType("STOCK_RECEIPT");
            command.setDocId(RECEIPT_ID);
            command.setDocNo("SR-0117-1");
            command.setBizType("RECEIPT");
            command.setWarehouseSiteId(WAREHOUSE_ID);
            command.setBizDate(LocalDate.of(2026, 12, 13));
            command.setOperator(OPERATOR);
            InboundLine line = new InboundLine();
            line.setLineNo(balance.getOnHandQty().intValue() / 10);
            line.setDocLineId(7001L);
            line.setMaterialId(MATERIAL_ID);
            line.setMaterialCode("M-0117");
            line.setBaseUnitId(BASE_UNIT_ID);
            line.setBaseUom("PCS");
            line.setQty(new BigDecimal("10"));
            line.setZoneSiteId(ZONE_ID);
            line.setLocationSiteId(LOCATION_ID);
            line.setLotNo("");
            line.setUnitCost(unitCost);
            command.setLines(List.of(line));
            engine.postInbound(command);
        }

        /** 从 mock 调用记录回放已插入的流水（postLine 可多次调用） */
        List<InventoryTransaction> transactions()
        {
            return org.mockito.Mockito.mockingDetails(transactionMapper).getInvocations().stream()
                    .filter(invocation -> "insert".equals(invocation.getMethod().getName()))
                    .map(invocation -> (InventoryTransaction) invocation.getArguments()[0])
                    .toList();
        }
    }
}
