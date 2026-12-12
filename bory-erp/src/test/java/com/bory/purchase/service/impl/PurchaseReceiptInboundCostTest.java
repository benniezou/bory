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
import com.bory.site.domain.Site;
import com.bory.site.mapper.SiteMapper;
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
 * BORY-12-0117 采购收货入库成本传递：收货过账行必须携带成本单价，
 * 口径为「订单单价 poPrice 优先、缺失或 ≤0 回退实收单价 price、两者皆不可用按 0 并 warn 留痕」，
 * 绝不静默伪造成本、绝不用移动均价兜底。余额移动加权由库存引擎按行单价完成，本测试用
 * 真实引擎实例（只读复用，不改动）验证加权结果。纯 Mockito，不启 Spring 上下文。
 */
class PurchaseReceiptInboundCostTest
{
    private static final Long MATERIAL_ID = 100L;
    private static final Long UNIT_ID = 500L;
    private static final Long WAREHOUSE_ID = 400L;
    private static final Long ZONE_ID = 200L;
    private static final Long LOCATION_ID = 300L;

    private static ListAppender<ILoggingEvent> logAppender;

    private PurchaseReceiptServiceImpl service;
    private IInventoryPostingService inventoryPostingService;
    private SiteMapper callerSiteMapper;
    private MaterialInfoFiller materialInfoFiller;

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
        logAppender.list.clear();
    }

    @AfterEach
    void tearDown()
    {
        SecurityContextHolder.clearContext();
    }

    // ---------- 成本口径：poPrice 优先、price 回退 ----------

    @Test
    void poPricePreferredOverReceivedPrice()
    {
        PurchaseReceiptItem item = item(10);
        item.setPoPrice(new BigDecimal("8.400000"));
        item.setPrice(new BigDecimal("9.900000"));

        InboundLine inbound = postInventoryAndCaptureLine(List.of(newLine(item, "5")));

        assertNotNull(inbound.getUnitCost(), "0117：收货过账行必须携带成本单价，不得为 null");
        assertEquals(0, inbound.getUnitCost().compareTo(new BigDecimal("8.4")),
                "订单单价可用时必须取 poPrice，不得用实收价覆盖");
        assertEquals(0, logAppender.list.stream()
                .filter(e -> e.getLevel().toString().equals("WARN")).count(), "有效单价不得产生 warn");
    }

    @Test
    void fallbackToReceivedPriceWhenPoPriceMissingOrNonPositive()
    {
        PurchaseReceiptItem missingPo = item(10);
        missingPo.setPoPrice(null);
        missingPo.setPrice(new BigDecimal("12.500000"));
        PurchaseReceiptItem zeroPo = item(20);
        zeroPo.setPoPrice(BigDecimal.ZERO);
        zeroPo.setPrice(new BigDecimal("7.500000"));

        List<InboundLine> inbounds = postInventoryAndCaptureLines(
                List.of(newLine(missingPo, "5"), newLine(zeroPo, "2")));

        assertEquals(2, inbounds.size());
        assertEquals(0, inbounds.get(0).getUnitCost().compareTo(new BigDecimal("12.5")),
                "poPrice 缺失应回退实收单价 price");
        assertEquals(0, inbounds.get(1).getUnitCost().compareTo(new BigDecimal("7.5")),
                "poPrice ≤ 0 应回退实收单价 price");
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

    // ---------- 形状断言：每单不多发查询，防 N+1 ----------

    @Test
    void postingCostResolutionIssuesNoExtraQueriesPerLine()
    {
        PurchaseReceiptItem first = item(10);
        first.setPoPrice(new BigDecimal("8.400000"));
        first.setPrice(new BigDecimal("9.900000"));
        PurchaseReceiptItem second = item(20);
        second.setPoPrice(new BigDecimal("3.200000"));
        second.setPrice(null);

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
        postInventoryAndCaptureLine(List.of(newLine(item, "5")));

        ArgumentCaptor<InboundCommand> captor = ArgumentCaptor.forClass(InboundCommand.class);
        verify(inventoryPostingService).postInbound(captor.capture());

        InventoryLotMapper lotMapper = mock(InventoryLotMapper.class);
        InventoryBalanceMapper balanceMapper = mock(InventoryBalanceMapper.class);
        InventoryTransactionMapper transactionMapper = mock(InventoryTransactionMapper.class);
        SiteMapper engineSiteMapper = mock(SiteMapper.class);
        when(engineSiteMapper.selectById(WAREHOUSE_ID)).thenReturn(site(WAREHOUSE_ID, "仓库", "/400/"));
        when(engineSiteMapper.selectById(ZONE_ID)).thenReturn(site(ZONE_ID, "库区", "/400/200/"));
        when(engineSiteMapper.selectById(LOCATION_ID)).thenReturn(site(LOCATION_ID, "库位", "/400/200/300/"));
        when(transactionMapper.selectCount(any())).thenReturn(0L);
        InventoryBalance balance = balance("10", "2");
        when(balanceMapper.selectForUpdate(anyLong(), anyLong(), anyLong(), anyLong(), any(), any()))
                .thenReturn(balance);

        InventoryPostingServiceHarness harness = new InventoryPostingServiceHarness(
                lotMapper, balanceMapper, transactionMapper, engineSiteMapper);
        harness.postingService.postInbound(captor.getValue());

        // (10×2 + 5×12.5) ÷ 15 = 5.5：行单价必须原样进引擎并得到加权余额成本
        assertEquals(0, balance.getUnitCost().compareTo(new BigDecimal("5.5")),
                "入库后余额成本应为移动加权 5.5，实际 " + balance.getUnitCost());
        ArgumentCaptor<InventoryTransaction> tx = ArgumentCaptor.forClass(InventoryTransaction.class);
        verify(transactionMapper).insert(tx.capture());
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
        PurchaseOrder order = new PurchaseOrder();
        order.setId(2L);
        order.setPoNo("PO-0117-1");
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
