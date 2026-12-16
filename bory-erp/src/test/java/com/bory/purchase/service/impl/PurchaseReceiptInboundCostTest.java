package com.bory.purchase.service.impl;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.core.domain.entity.SysUser;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.inventory.domain.InventoryBalance;
import com.bory.inventory.domain.InventoryTransaction;
import com.bory.inventory.domain.dto.InboundCommand;
import com.bory.inventory.domain.dto.InboundLine;
import com.bory.inventory.integration.InventoryFreezeGuard;
import com.bory.inventory.mapper.InventoryBalanceMapper;
import com.bory.inventory.mapper.InventoryLotMapper;
import com.bory.inventory.mapper.InventoryReservationMapper;
import com.bory.inventory.mapper.InventoryTransactionMapper;
import com.bory.inventory.service.IInventoryPostingService;
import com.bory.material.domain.Material;
import com.bory.material.service.MaterialInfoFiller;
import com.bory.purchase.domain.PurchaseOrder;
import com.bory.purchase.domain.PurchaseOrderItem;
import com.bory.purchase.domain.PurchaseReceipt;
import com.bory.purchase.domain.PurchaseReceiptItem;
import com.bory.gad.site.domain.Site;
import com.bory.gad.site.mapper.SiteMapper;
import com.bory.system.service.IBusinessCodeService;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * BORY-12-0117 采购收货入库成本传递 + Q151 裁定 ①（库存成本统一不含税）：收货行 {@code price}/{@code po_price}
 * 存含税单价，过账行必须携带<b>摊掉进项税</b>的成本单价，即
 * {@code unit_cost = ROUND(含税单价 / (1 + taxrate/100), 6)}（8.4 ÷ 1.13 = 7.433628）。
 * <p>
 * 取价口径：订单单价 poPrice 优先、缺失或 ≤0 回退实收单价 price；税率口径：行税率优先、缺失取单据头
 * （收货单头 → 采购订单头）；单价双缺或税率行头均缺时按 0 传价并 warn 留痕——<b>绝不把含税单价冒充
 * 不含税成本</b>、绝不静默伪造成本、绝不用移动均价兜底。摊税只在 resolveInboundUnitCost 完成一次。
 * 余额移动加权由库存引擎按行单价完成，本测试用真实引擎实例（只读复用，不改动）验证加权结果。
 * 纯 Mockito，不启 Spring 上下文。
 */
class PurchaseReceiptInboundCostTest
{
    private static final Long MATERIAL_ID = 100L;
    private static final Long UNIT_ID = 500L;
    private static final Long WAREHOUSE_ID = 400L;
    private static final Long ZONE_ID = 200L;
    private static final Long LOCATION_ID = 300L;

    /** 税点 13%（percent-number），Q151 裁定 ① 的摊税基准样例：8.4 ÷ 1.13 = 7.433628 */
    private static final BigDecimal TAX_13 = new BigDecimal("13.00");

    private static ListAppender<ILoggingEvent> logAppender;

    private PurchaseReceiptServiceImpl service;
    private IInventoryPostingService inventoryPostingService;
    private SiteMapper callerSiteMapper;
    private MaterialInfoFiller materialInfoFiller;

    /** 单据头税率兜底链（Q151 裁定 ①）：收货单头 → 采购订单头；null 表示未维护 */
    private BigDecimal receiptHeaderTaxRate;
    private BigDecimal orderHeaderTaxRate;

    @BeforeAll
    static void initTableInfo()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, InventoryTransaction.class);
        logAppender = new ListAppender<>();
        logAppender.start();
        ((Logger) LoggerFactory.getLogger(PurchaseReceiptServiceImpl.class)).addAppender(logAppender);
    }

    @AfterAll
    static void detachAppender()
    {
        ((Logger) LoggerFactory.getLogger(PurchaseReceiptServiceImpl.class)).detachAppender(logAppender);
    }

    @BeforeEach
    void setUp()
    {
        inventoryPostingService = mock(IInventoryPostingService.class);
        materialInfoFiller = mock(MaterialInfoFiller.class);
        callerSiteMapper = mock(SiteMapper.class);
        service = new PurchaseReceiptServiceImpl();
        inject("inventoryPostingService", inventoryPostingService);
        inject("materialInfoFiller", materialInfoFiller);
        inject("siteMapper", callerSiteMapper);

        when(materialInfoFiller.loadMaterials(any())).thenReturn(Map.of(MATERIAL_ID, material()));
        when(materialInfoFiller.loadUnitNames(any())).thenReturn(Map.of(UNIT_ID, "PCS"));
        when(callerSiteMapper.selectById(anyLong())).thenReturn(location());

        SysUser sysUser = new SysUser();
        sysUser.setUserName("tester");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(new LoginUser(1L, null, sysUser, Set.of()), null));
        receiptHeaderTaxRate = null;
        orderHeaderTaxRate = null;
        logAppender.list.clear();
    }

    @AfterEach
    void tearDown()
    {
        SecurityContextHolder.clearContext();
    }

    // ---------- 成本口径：含税取价 poPrice 优先、price 回退，再摊税为不含税 ----------

    @Test
    void poPricePreferredOverReceivedPrice()
    {
        PurchaseReceiptItem item = item(10);
        item.setPoPrice(new BigDecimal("8.400000"));
        item.setPrice(new BigDecimal("9.900000"));
        item.setTaxrate(TAX_13);

        InboundLine inbound = postInventoryAndCaptureLine(List.of(newLine(item, "5")));

        assertNotNull(inbound.getUnitCost(), "0117：收货过账行必须携带成本单价，不得为 null");
        assertEquals(0, inbound.getUnitCost().compareTo(new BigDecimal("7.433628")),
                "订单单价可用时取 poPrice 摊税（8.4 ÷ 1.13 = 7.433628），不得用实收价覆盖，也不得留含税 8.4，实际 "
                        + inbound.getUnitCost());
        assertEquals(0, logAppender.list.stream()
                .filter(e -> e.getLevel().toString().equals("WARN")).count(), "有效单价与税率不得产生 warn");
    }

    @Test
    void fallbackToReceivedPriceWhenPoPriceMissingOrNonPositive()
    {
        PurchaseReceiptItem missingPo = item(10);
        missingPo.setPoPrice(null);
        missingPo.setPrice(new BigDecimal("12.500000"));
        missingPo.setTaxrate(TAX_13);
        PurchaseReceiptItem zeroPo = item(20);
        zeroPo.setPoPrice(BigDecimal.ZERO);
        zeroPo.setPrice(new BigDecimal("7.500000"));
        zeroPo.setTaxrate(TAX_13);

        List<InboundLine> inbounds = postInventoryAndCaptureLines(
                List.of(newLine(missingPo, "5"), newLine(zeroPo, "2")));

        assertEquals(2, inbounds.size());
        assertEquals(0, inbounds.get(0).getUnitCost().compareTo(new BigDecimal("11.061947")),
                "poPrice 缺失应回退实收单价并摊税（12.5 ÷ 1.13 = 11.061947）");
        assertEquals(0, inbounds.get(1).getUnitCost().compareTo(new BigDecimal("6.637168")),
                "poPrice ≤ 0 应回退实收单价并摊税（7.5 ÷ 1.13 = 6.637168）");
    }

    @Test
    void bothPricesMissingPostsZeroWithWarnAndNeverThrows()
    {
        PurchaseReceiptItem nullBoth = item(10);
        nullBoth.setPoPrice(null);
        nullBoth.setPrice(null);
        PurchaseReceiptItem nonPositiveBoth = item(20);
        nonPositiveBoth.setPoPrice(new BigDecimal("-1"));
        nonPositiveBoth.setPrice(BigDecimal.ZERO);

        List<InboundLine> inbounds = assertDoesNotThrow(() -> postInventoryAndCaptureLines(
                List.of(newLine(nullBoth, "5"), newLine(nonPositiveBoth, "3"))));

        assertEquals(0, inbounds.get(0).getUnitCost().compareTo(BigDecimal.ZERO), "双缺失必须按 0 过账（交引擎沿用余额成本）");
        assertEquals(0, inbounds.get(1).getUnitCost().compareTo(BigDecimal.ZERO), "双非正必须按 0 过账，不得伪造正成本");
        List<ILoggingEvent> warns = logAppender.list.stream()
                .filter(e -> e.getLevel().toString().equals("WARN")).toList();
        assertEquals(2, warns.size(), "每行单价缺失都要 warn 留痕，不得静默");
        String merged = warns.stream().map(ILoggingEvent::getFormattedMessage).reduce("", String::concat);
        org.junit.jupiter.api.Assertions.assertTrue(merged.contains("GR-0117-1"),
                "warn 需带单号可追溯，实际：" + merged);
        org.junit.jupiter.api.Assertions.assertTrue(merged.contains("10") && merged.contains("20"),
                "warn 需带行号定位，实际：" + merged);
    }

    // ---------- 税率来源（Q151 裁定 ①）：行税率优先 → 收货单头 → 采购订单头 ----------

    @Test
    void lineTaxRateWinsOverDocumentHeader()
    {
        receiptHeaderTaxRate = new BigDecimal("6.00");
        orderHeaderTaxRate = new BigDecimal("9.00");
        PurchaseReceiptItem item = item(10);
        item.setPoPrice(new BigDecimal("8.400000"));
        item.setTaxrate(TAX_13);

        InboundLine inbound = postInventoryAndCaptureLine(List.of(newLine(item, "5")));

        assertEquals(0, inbound.getUnitCost().compareTo(new BigDecimal("7.433628")),
                "行税率 13 必须优先于单头 6/9（按 6 算得 7.924528 即口径错误），实际 " + inbound.getUnitCost());
    }

    @Test
    void missingLineTaxRateFallsBackToReceiptHeader()
    {
        receiptHeaderTaxRate = TAX_13;
        orderHeaderTaxRate = new BigDecimal("6.00");
        PurchaseReceiptItem item = item(10);
        item.setPoPrice(new BigDecimal("8.400000"));
        item.setTaxrate(null);

        InboundLine inbound = postInventoryAndCaptureLine(List.of(newLine(item, "5")));

        assertEquals(0, inbound.getUnitCost().compareTo(new BigDecimal("7.433628")),
                "行税率缺失时必须取收货单头税率，实际 " + inbound.getUnitCost());
    }

    @Test
    void missingLineAndReceiptHeaderFallsBackToOrderHeader()
    {
        orderHeaderTaxRate = TAX_13;
        PurchaseReceiptItem item = item(10);
        item.setPoPrice(new BigDecimal("8.400000"));
        item.setTaxrate(null);

        InboundLine inbound = postInventoryAndCaptureLine(List.of(newLine(item, "5")));

        assertEquals(0, inbound.getUnitCost().compareTo(new BigDecimal("7.433628")),
                "行与收货单头均未维护时应取采购订单头税率（applyAmounts 同源规则），实际 " + inbound.getUnitCost());
    }

    @Test
    void noTaxRateAnywhereWarnsAndNeverPostsInclusivePrice()
    {
        PurchaseReceiptItem item = item(10);
        item.setPoPrice(new BigDecimal("8.400000"));
        item.setPrice(new BigDecimal("9.900000"));
        item.setTaxrate(null);

        InboundLine inbound = postInventoryAndCaptureLine(List.of(newLine(item, "5")));

        assertEquals(0, inbound.getUnitCost().compareTo(BigDecimal.ZERO),
                "税率行头均缺失时按 0 传价交引擎沿用余额成本，不得落含税 8.4/9.9，实际 " + inbound.getUnitCost());
        List<ILoggingEvent> warns = logAppender.list.stream()
                .filter(e -> e.getLevel().toString().equals("WARN")).toList();
        assertEquals(1, warns.size(), "税率缺失必须 warn 留痕");
        String message = warns.get(0).getFormattedMessage();
        org.junit.jupiter.api.Assertions.assertTrue(message.contains("不得以含税单价"),
                "warn 需说明不得冒充不含税成本，实际：" + message);
        org.junit.jupiter.api.Assertions.assertTrue(message.contains("GR-0117-1") && message.contains("10"),
                "warn 需带单号与行号可追溯，实际：" + message);
    }

    @Test
    void zeroTaxRatePostsInclusivePriceWithoutWarn()
    {
        PurchaseReceiptItem item = item(10);
        item.setPoPrice(new BigDecimal("8.400000"));
        item.setTaxrate(new BigDecimal("0.00"));

        InboundLine inbound = postInventoryAndCaptureLine(List.of(newLine(item, "5")));

        assertEquals(0, inbound.getUnitCost().compareTo(new BigDecimal("8.4")),
                "零税率摊税除数为 1，不含税成本即含税单价，实际 " + inbound.getUnitCost());
        assertEquals(6, inbound.getUnitCost().scale(), "成本单价统一 6 位小数");
        assertEquals(0, logAppender.list.stream()
                .filter(e -> e.getLevel().toString().equals("WARN")).count(), "零税率是明确处理，不得 warn");
    }

    @Test
    void taxSplitKeepsSixDecimalHalfUpPrecision()
    {
        assertEquals(0, service.resolveInboundUnitCost("GR-0117-1", priced("2.000000", TAX_13), null)
                .compareTo(new BigDecimal("1.769912")), "2.000000 ÷ 1.13 = 1.76991150… → HALF_UP 6 位 1.769912");
        assertEquals(0, service.resolveInboundUnitCost("GR-0117-1", priced("1.000000", TAX_13), null)
                .compareTo(new BigDecimal("0.884956")), "1.000000 ÷ 1.13 = 0.88495575… → 0.884956");
        assertEquals(0, service.resolveInboundUnitCost("GR-0117-1", priced("1.130000", TAX_13), null)
                .compareTo(new BigDecimal("1.000000")), "整除场景不得引入尾差");
        assertEquals(0, service.resolveInboundUnitCost("GR-0117-1", priced("0.000001", TAX_13), null)
                .compareTo(new BigDecimal("0.000001")), "极小值摊税后按 6 位保留为 0.000001，不得冲成 0");
    }

    @Test
    void multipleLinesWeightBalanceWithUntaxedCost()
    {
        PurchaseReceiptItem first = item(10);
        first.setPoPrice(new BigDecimal("8.400000"));
        first.setTaxrate(TAX_13);
        PurchaseReceiptItem second = item(20);
        second.setPoPrice(new BigDecimal("12.500000"));
        second.setTaxrate(TAX_13);
        List<Object> lines = List.of(newLine(first, "5"), newLine(second, "2"));

        List<InboundLine> inbounds = postInventoryAndCaptureLines(lines);
        assertEquals(0, inbounds.get(0).getUnitCost().compareTo(new BigDecimal("7.433628")));
        assertEquals(0, inbounds.get(1).getUnitCost().compareTo(new BigDecimal("11.061947")));

        InventoryBalance balance = balance("10", "2");
        InventoryPostingServiceHarness harness = engineOnBalance(balance);
        ArgumentCaptor<InboundCommand> captor = ArgumentCaptor.forClass(InboundCommand.class);
        verify(inventoryPostingService).postInbound(captor.capture());
        harness.postingService().postInbound(captor.getValue());

        // (10×2 + 5×7.433628) ÷ 15 = 3.811209；(15×3.811209 + 2×11.061947) ÷ 17 = 4.664237
        assertEquals(0, balance.getUnitCost().compareTo(new BigDecimal("4.664237")),
                "多明细余额加权必须按摊税后的不含税成本逐行累加，实际 " + balance.getUnitCost());
        ArgumentCaptor<InventoryTransaction> tx = ArgumentCaptor.forClass(InventoryTransaction.class);
        verify(harness.transactionMapper(), times(2)).insert(tx.capture());
        List<BigDecimal> costs = tx.getAllValues().stream().map(InventoryTransaction::getUnitCost).toList();
        assertEquals(0, costs.get(0).compareTo(new BigDecimal("7.433628")), "第一条流水成本必须不含税");
        assertEquals(0, costs.get(1).compareTo(new BigDecimal("11.061947")), "第二条流水成本必须不含税");
    }

    @Test
    void repeatedPostingNeverSplitsTaxTwice()
    {
        PurchaseReceiptItem item = item(10);
        item.setPoPrice(new BigDecimal("8.400000"));
        item.setTaxrate(TAX_13);
        Object line = newLine(item, "5");

        List<InboundLine> firstPass = postInventoryAndCaptureLines(List.of(line));
        org.mockito.Mockito.reset(inventoryPostingService);
        List<InboundLine> secondPass = postInventoryAndCaptureLines(List.of(line));

        assertEquals(0, firstPass.get(0).getUnitCost().compareTo(new BigDecimal("7.433628")));
        assertEquals(0, secondPass.get(0).getUnitCost().compareTo(new BigDecimal("7.433628")),
                "重复过账必须仍摊一次税（二次摊税会得到 6.578432），实际 " + secondPass.get(0).getUnitCost());
        assertEquals(0, item.getPoPrice().compareTo(new BigDecimal("8.400000")), "摊税不得回写收货行含税单价");
        assertEquals(0, item.getTaxrate().compareTo(TAX_13), "摊税不得改写行税率");
    }

    // ---------- 形状断言：每单不多发查询，防 N+1 ----------

    @Test
    void postingCostResolutionIssuesNoExtraQueriesPerLine()
    {
        PurchaseReceiptItem first = item(10);
        first.setPoPrice(new BigDecimal("8.400000"));
        first.setPrice(new BigDecimal("9.900000"));
        first.setTaxrate(TAX_13);
        PurchaseReceiptItem second = item(20);
        second.setPoPrice(new BigDecimal("3.200000"));
        second.setPrice(null);
        second.setTaxrate(TAX_13);

        postInventoryAndCaptureLines(List.of(newLine(first, "5"), newLine(second, "2")));

        verify(inventoryPostingService, times(1)).postInbound(any(InboundCommand.class));
        verify(materialInfoFiller, times(1)).loadMaterials(any());
        verify(materialInfoFiller, times(1)).loadUnitNames(any());
        // 同库位两行只查一次地点；取单价不得逐行回查订单行/物料主档（不新增查询）
        verify(callerSiteMapper, times(1)).selectById(LOCATION_ID);
        verifyNoFieldQueryIssued();
    }

    /** 收货服务自身不新增 mapper 查询：本测试路径只注入过账/主档填充/地点三类依赖，多发的 mapper 会直接 NPE，这里显式固化「零额外查询」 */
    private void verifyNoFieldQueryIssued()
    {
        try
        {
            for (Field f : PurchaseReceiptServiceImpl.class.getDeclaredFields())
            {
                if (f.getName().equals("log"))
                {
                    continue;
                }
                f.setAccessible(true);
                Object value = f.get(service);
                if (value == null && !f.getName().equals("purchaseReceiptMapper")
                        && !f.getName().equals("purchaseReceiptItemMapper")
                        && !f.getName().equals("purchaseOrderMapper")
                        && !f.getName().equals("purchaseOrderItemMapper")
                        && !f.getName().equals("purchaseOrderService")
                        && !f.getName().equals("businessCodeService")
                        && !f.getName().equals("infoFiller")
                        && !f.getName().equals("assetCapitalizationService")
                        && !f.getName().equals("exchangeRateService"))
                {
                    throw new AssertionError("postInventory 依赖面外出现未注入字段：" + f.getName());
                }
            }
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException(e);
        }
    }

    // ---------- 余额加权端到端：真实引擎只读复用 ----------

    @Test
    void engineWeightsBalanceWithInboundUnitCost()
    {
        PurchaseReceiptItem item = item(10);
        item.setPoPrice(new BigDecimal("12.500000"));
        item.setPrice(new BigDecimal("999.000000"));
        // 零税率：摊税除数为 1，不含税成本即含税单价本身（属明确处理，非混合口径）
        item.setTaxrate(BigDecimal.ZERO);
        postInventoryAndCaptureLine(List.of(newLine(item, "5")));

        ArgumentCaptor<InboundCommand> captor = ArgumentCaptor.forClass(InboundCommand.class);
        verify(inventoryPostingService).postInbound(captor.capture());

        InventoryBalance balance = balance("10", "2");
        InventoryPostingServiceHarness harness = engineOnBalance(balance);
        harness.postingService().postInbound(captor.getValue());

        // 零税率下 (10×2 + 5×12.5) ÷ 15 = 5.5：摊税后的行单价必须原样进引擎并得到加权余额成本
        assertEquals(0, balance.getUnitCost().compareTo(new BigDecimal("5.5")),
                "入库后余额成本应为移动加权 5.5，实际 " + balance.getUnitCost());
        ArgumentCaptor<InventoryTransaction> tx = ArgumentCaptor.forClass(InventoryTransaction.class);
        verify(harness.transactionMapper()).insert(tx.capture());
        assertEquals(0, tx.getValue().getUnitCost().compareTo(new BigDecimal("12.5")));
        assertEquals(0, tx.getValue().getChangeAmount().compareTo(new BigDecimal("62.50")),
                "流水金额 = 数量 × 行单价（2 位口径）");
    }

    private record InventoryPostingServiceHarness(com.bory.inventory.service.impl.InventoryPostingServiceImpl postingService,
            InventoryLotMapper lotMapper, InventoryBalanceMapper balanceMapper,
            InventoryTransactionMapper transactionMapper, SiteMapper siteMapper)
    {
        InventoryPostingServiceHarness(InventoryLotMapper lotMapper, InventoryBalanceMapper balanceMapper,
                InventoryTransactionMapper transactionMapper, SiteMapper siteMapper)
        {
            this(new com.bory.inventory.service.impl.InventoryPostingServiceImpl(lotMapper, balanceMapper,
                    transactionMapper, mock(InventoryReservationMapper.class), siteMapper,
                    mock(IBusinessCodeService.class), mock(ApplicationEventPublisher.class),
                    mock(InventoryFreezeGuard.class)), lotMapper, balanceMapper, transactionMapper, siteMapper);
        }
    }

    /** 真实库存引擎只读复用：余额由调用方持有，过账后可直接断言其移动加权结果 */
    private InventoryPostingServiceHarness engineOnBalance(InventoryBalance balance)
    {
        InventoryLotMapper lotMapper = mock(InventoryLotMapper.class);
        InventoryBalanceMapper balanceMapper = mock(InventoryBalanceMapper.class);
        InventoryTransactionMapper transactionMapper = mock(InventoryTransactionMapper.class);
        SiteMapper engineSiteMapper = mock(SiteMapper.class);
        when(engineSiteMapper.selectById(WAREHOUSE_ID)).thenReturn(site(WAREHOUSE_ID, "仓库", "/400/"));
        when(engineSiteMapper.selectById(ZONE_ID)).thenReturn(site(ZONE_ID, "库区", "/400/200/"));
        when(engineSiteMapper.selectById(LOCATION_ID)).thenReturn(site(LOCATION_ID, "库位", "/400/200/300/"));
        when(transactionMapper.selectCount(any())).thenReturn(0L);
        when(balanceMapper.selectForUpdate(anyLong(), anyLong(), anyLong(), anyLong(), any(), any()))
                .thenReturn(balance);
        return new InventoryPostingServiceHarness(lotMapper, balanceMapper, transactionMapper, engineSiteMapper);
    }

    private PurchaseReceiptItem priced(String inclusivePrice, BigDecimal taxrate)
    {
        PurchaseReceiptItem item = item(10);
        item.setPoPrice(new BigDecimal(inclusivePrice));
        item.setTaxrate(taxrate);
        return item;
    }

    // ---------- 组装 ----------

    private void inject(String field, Object value)
    {
        try
        {
            Field f = PurchaseReceiptServiceImpl.class.getDeclaredField(field);
            f.setAccessible(true);
            f.set(service, value);
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException(e);
        }
    }

    private Material material()
    {
        Material material = new Material();
        material.setId(MATERIAL_ID);
        material.setMaterialCode("M-0117");
        material.setMaterialName("0117 测试物料");
        material.setIsBatch("0");
        return material;
    }

    private Site location()
    {
        return site(LOCATION_ID, "库位", "/400/200/300/");
    }

    private Site site(Long id, String name, String nodePath)
    {
        Site site = new Site();
        site.setId(id);
        site.setSiteName(name);
        site.setNodePath(nodePath);
        site.setParentId(id.equals(WAREHOUSE_ID) ? null : (id.equals(ZONE_ID) ? WAREHOUSE_ID : ZONE_ID));
        site.setStatus("ENABLED");
        return site;
    }

    private PurchaseReceiptItem item(int lineNo)
    {
        PurchaseReceiptItem item = new PurchaseReceiptItem();
        item.setId((long) lineNo);
        item.setLineNo(lineNo);
        item.setMaterialId(MATERIAL_ID);
        item.setUnitId(UNIT_ID);
        item.setLocationId(LOCATION_ID);
        item.setWarehouseId(WAREHOUSE_ID);
        return item;
    }

    private Object newLine(PurchaseReceiptItem item, String qualified)
    {
        try
        {
            Class<?> recordType = Class.forName(
                    "com.bory.purchase.service.impl.PurchaseReceiptServiceImpl$ReceiptLine");
            Constructor<?> ctor = recordType.getDeclaredConstructor(PurchaseReceiptItem.class,
                    PurchaseOrderItem.class, BigDecimal.class, BigDecimal.class);
            ctor.setAccessible(true);
            return ctor.newInstance(item, null, new BigDecimal(qualified), new BigDecimal(qualified));
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException(e);
        }
    }

    private InboundLine postInventoryAndCaptureLine(List<Object> lines)
    {
        return postInventoryAndCaptureLines(lines).get(0);
    }

    private List<InboundLine> postInventoryAndCaptureLines(List<Object> lines)
    {
        PurchaseReceipt receipt = new PurchaseReceipt();
        receipt.setId(1L);
        receipt.setReceiptNo("GR-0117-1");
        receipt.setSupplierId(9L);
        receipt.setReceiptDate(LocalDate.of(2026, 12, 13));
        receipt.setTaxRate(receiptHeaderTaxRate);
        PurchaseOrder order = new PurchaseOrder();
        order.setId(2L);
        order.setPoNo("PO-0117-1");
        order.setTaxRate(orderHeaderTaxRate);
        try
        {
            Method m = PurchaseReceiptServiceImpl.class.getDeclaredMethod("postInventory",
                    PurchaseReceipt.class, List.class, PurchaseOrder.class);
            m.setAccessible(true);
            m.invoke(service, receipt, lines, order);
        }
        catch (InvocationTargetException e)
        {
            if (e.getCause() instanceof RuntimeException runtimeException)
            {
                throw runtimeException;
            }
            throw new IllegalStateException(e.getCause());
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException(e);
        }
        ArgumentCaptor<InboundCommand> captor = ArgumentCaptor.forClass(InboundCommand.class);
        verify(inventoryPostingService, times(lines.isEmpty() ? 0 : 1)).postInbound(captor.capture());
        return captor.getValue().getLines();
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
}
