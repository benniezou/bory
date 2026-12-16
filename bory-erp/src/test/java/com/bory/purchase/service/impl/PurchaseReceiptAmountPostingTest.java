package com.bory.purchase.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.gad.asset.service.IAssetCapitalizationService;
import com.bory.common.core.domain.entity.SysUser;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.common.exception.ServiceException;
import com.bory.exchange.service.IExchangeRateService;
import com.bory.inventory.domain.dto.InboundCommand;
import com.bory.inventory.domain.dto.InboundLine;
import com.bory.inventory.service.IInventoryPostingService;
import com.bory.material.domain.Material;
import com.bory.material.service.MaterialInfoFiller;
import com.bory.purchase.domain.PurchaseOrder;
import com.bory.purchase.domain.PurchaseOrderItem;
import com.bory.purchase.domain.PurchaseReceipt;
import com.bory.purchase.domain.PurchaseReceiptItem;
import com.bory.purchase.mapper.PurchaseOrderItemMapper;
import com.bory.purchase.mapper.PurchaseOrderMapper;
import com.bory.purchase.mapper.PurchaseReceiptItemMapper;
import com.bory.purchase.mapper.PurchaseReceiptMapper;
import com.bory.purchase.service.IPurchaseOrderService;
import com.bory.purchase.service.support.PurchaseInfoFiller;
import com.bory.gad.site.domain.Site;
import com.bory.gad.site.mapper.SiteMapper;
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
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 采购收货金额/汇率落库（BORY-12-0147）：原生收货单金额与汇率此前全空，
 * 服务端必须按订单行含税单价 × 本次到货数量与税率重算并落库（口径对齐
 * PurchaseOrderServiceImpl#normalize），汇率经汇率模块统一入口取值：
 * CNY 直接落 1，外币取不到汇率时拒绝收货而不是静默落 0/1。
 * 同时回归保护批 4 的入库批次清洗（BORY-12-0118）不回退。
 */
@ExtendWith(MockitoExtension.class)
class PurchaseReceiptAmountPostingTest
{
    private static final LocalDate RECEIPT_DATE = LocalDate.of(2026, 12, 10);

    @BeforeAll
    static void initTableInfo()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, PurchaseReceipt.class);
        TableInfoHelper.initTableInfo(assistant, PurchaseReceiptItem.class);
        TableInfoHelper.initTableInfo(assistant, PurchaseOrder.class);
        TableInfoHelper.initTableInfo(assistant, PurchaseOrderItem.class);
    }

    @Mock
    private PurchaseReceiptMapper purchaseReceiptMapper;

    @Mock
    private PurchaseReceiptItemMapper purchaseReceiptItemMapper;

    @Mock
    private PurchaseOrderMapper purchaseOrderMapper;

    @Mock
    private PurchaseOrderItemMapper purchaseOrderItemMapper;

    @Mock
    private IPurchaseOrderService purchaseOrderService;

    @Mock
    private IBusinessCodeService businessCodeService;

    @Mock
    private PurchaseInfoFiller infoFiller;

    @Mock
    private IInventoryPostingService inventoryPostingService;

    @Mock
    private MaterialInfoFiller materialInfoFiller;

    @Mock
    private SiteMapper siteMapper;

    @Mock
    private IAssetCapitalizationService assetCapitalizationService;

    @Mock
    private IExchangeRateService exchangeRateService;

    @InjectMocks
    private PurchaseReceiptServiceImpl service;

    @BeforeEach
    void setUp()
    {
        // 公共桩并非每个用例都会全部触达（拒绝类用例提前抛出），统一 lenient
        lenient().when(materialInfoFiller.loadMaterials(any())).thenReturn(Map.of(100L, material("0")));
        lenient().when(materialInfoFiller.loadUnitNames(any())).thenReturn(Map.of(500L, "PCS"));
        lenient().when(siteMapper.selectById(anyLong())).thenAnswer(inv -> site((Long) inv.getArgument(0)));
        lenient().when(businessCodeService.generate("PURCHASE_RECEIPT")).thenReturn("GR20261210001");
        SysUser sysUser = new SysUser();
        sysUser.setUserName("tester");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(new LoginUser(1L, null, sysUser, Set.of()), null));
    }

    @org.junit.jupiter.api.AfterEach
    void tearDown()
    {
        SecurityContextHolder.clearContext();
    }

    // ---------- CNY：金额税额按订单行单价重算落库 ----------

    @Test
    void cnyReceiptPersistsAmountsAndUnitRate()
    {
        stubOrder("CNY", orderItem(1001L, "100.000000", "13.00"));
        service.createReceipt(receipt(4, 4));

        PurchaseReceipt saved = captureReceipt();
        assertEquals("CNY", saved.getCurrency());
        assertAmount("1", saved.getExchangeRate());
        assertAmount("400.00", saved.getTotalAmount());
        assertAmount("353.98", saved.getUntaxedAmount());
        assertAmount("46.02", saved.getTaxAmount());
        assertAmount("353.98", saved.getOrigAmount());
        assertAmount("46.02", saved.getOrigTaxAmount());
        assertAmount("13.00", saved.getTaxRate());
        assertEquals("Y", saved.getIncludeTax());

        PurchaseReceiptItem item = captureItems(1).get(0);
        assertAmount("100.000000", item.getPrice());
        assertAmount("100.000000", item.getPoPrice());
        assertAmount("13.00", item.getTaxrate());
        assertAmount("1", item.getRate());
        assertAmount("353.98", item.getOamt());
        assertAmount("46.02", item.getOtax());
        assertAmount("353.98", item.getAmt());
        assertAmount("46.02", item.getTax());
        assertEquals("Y", item.getIncludeTax());
    }

    // ---------- 外币：汇率来自既有汇率服务，本币金额 = 原币 × 汇率 ----------

    @Test
    void usdReceiptTakesRateFromExchangeService()
    {
        when(exchangeRateService.getRate(eq("USD"), isNull(), isNull(), eq(RECEIPT_DATE), isNull()))
                .thenReturn(new BigDecimal("7.123456"));
        stubOrder("USD", orderItem(1001L, "10.000000", "13.00"));
        service.createReceipt(receipt(3, 3));

        PurchaseReceipt saved = captureReceipt();
        assertEquals("USD", saved.getCurrency());
        assertAmount("7.123456", saved.getExchangeRate());
        assertAmount("26.55", saved.getOrigAmount());
        assertAmount("3.45", saved.getOrigTaxAmount());
        // 26.55×7.123456=189.127757→189.13；3.45×7.123456=24.575923→24.58
        assertAmount("189.13", saved.getUntaxedAmount());
        assertAmount("24.58", saved.getTaxAmount());
        assertAmount("213.71", saved.getTotalAmount());

        PurchaseReceiptItem item = captureItems(1).get(0);
        assertAmount("7.123456", item.getRate());
        assertAmount("26.55", item.getOamt());
        assertAmount("189.13", item.getAmt());
        assertAmount("24.58", item.getTax());
        verify(exchangeRateService).getRate("USD", null, null, RECEIPT_DATE, null);
    }

    @Test
    void rmbOrderNormalizesToCnyWithoutRateLookup()
    {
        stubOrder("RMB", orderItem(1001L, "50.000000", "13.00"));
        service.createReceipt(receipt(2, 2));

        PurchaseReceipt saved = captureReceipt();
        assertEquals("CNY", saved.getCurrency());
        assertAmount("1", saved.getExchangeRate());
        // 2×50=100.00 含税；100/1.13=88.495575→88.50
        assertAmount("100.00", saved.getTotalAmount());
        assertAmount("88.50", saved.getUntaxedAmount());
        assertAmount("11.50", saved.getTaxAmount());
        verify(exchangeRateService, never()).getRate(any(), any(), any(), any(), any());
    }

    @Test
    void missingExchangeRateRejectsReceiptWithoutPersisting()
    {
        when(exchangeRateService.getRate(eq("USD"), isNull(), isNull(), eq(RECEIPT_DATE), isNull()))
                .thenThrow(new ServiceException("未找到 USD 在 2026-12-10（含此前）的汇率，请先同步汇率数据"));
        stubOrder("USD", orderItem(1001L, "10.000000", "13.00"));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.createReceipt(receipt(3, 3)));
        assertTrue(ex.getMessage().contains("汇率"), ex.getMessage());
        verify(purchaseReceiptMapper, never()).insert(any(PurchaseReceipt.class));
        verify(purchaseReceiptItemMapper, never()).insert(any(PurchaseReceiptItem.class));
    }

    // ---------- 单价缺失：对齐订单 normalize 的 nvl 口径按 0 计算，显式落零 ----------

    @Test
    void nullUnitPriceFallsBackToZeroAmounts()
    {
        stubOrder("CNY", orderItem(1001L, null, "13.00"));
        service.createReceipt(receipt(5, 5));

        PurchaseReceiptItem item = captureItems(1).get(0);
        assertAmount("0", item.getPrice());
        assertAmount("0.00", item.getOamt());
        assertAmount("0.00", item.getOtax());
        assertAmount("0.00", item.getAmt());
        assertAmount("0.00", item.getTax());
        assertAmount("0.00", captureReceipt().getTotalAmount());
    }

    @Test
    void nullTaxRateEverywhereRejectsReceipt()
    {
        PurchaseOrder order = order("CNY");
        order.setTaxRate(null);
        when(purchaseOrderMapper.selectByIdForUpdate(2L)).thenReturn(order);
        when(purchaseOrderItemMapper.selectList(any())).thenReturn(List.of(orderItem(1001L, "10.000000", null)));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.createReceipt(receipt(1, 1)));
        assertTrue(ex.getMessage().contains("税率"), ex.getMessage());
        verify(purchaseReceiptMapper, never()).insert(any(PurchaseReceipt.class));
    }

    // ---------- 回归保护（批 4 / BORY-12-0118）：非批次物料入库批次清洗不回退 ----------

    @Test
    void lotCleaningRegressionNonBatchMaterialClearsLotNo()
    {
        PurchaseReceiptItem receiptItem = receiptItem(4, 4);
        receiptItem.setBatchNo(" LOT-A ");
        stubOrder("CNY", orderItem(1001L, "100.000000", "13.00"));
        service.createReceipt(receiptWith(receiptItem));

        ArgumentCaptor<InboundCommand> captor = ArgumentCaptor.forClass(InboundCommand.class);
        verify(inventoryPostingService).postInbound(captor.capture());
        InboundLine inbound = captor.getValue().getLines().get(0);
        assertEquals("", inbound.getLotNo(), "非批次物料入库批次号必须清洗为空串（BORY-12-0118 口径）");
    }

    // ---------- helpers ----------

    private void stubOrder(String currency, PurchaseOrderItem... items)
    {
        when(purchaseOrderMapper.selectByIdForUpdate(2L)).thenReturn(order(currency));
        when(purchaseOrderItemMapper.selectList(any())).thenReturn(List.of(items));
    }

    private PurchaseOrder order(String currency)
    {
        PurchaseOrder order = new PurchaseOrder();
        order.setId(2L);
        order.setPoNo("PO20261210001");
        order.setSupplierId(9L);
        order.setAuditStatus("2");
        order.setPoStatus("0");
        order.setCurrency(currency);
        order.setTaxRate(new BigDecimal("13.00"));
        return order;
    }

    private PurchaseOrderItem orderItem(Long id, String unitPrice, String taxRate)
    {
        PurchaseOrderItem item = new PurchaseOrderItem();
        item.setId(id);
        item.setPoId(2L);
        item.setLineNo(10);
        item.setMaterialId(100L);
        item.setUnitId(500L);
        item.setOrderQty(new BigDecimal("100"));
        item.setReceivedQty(BigDecimal.ZERO);
        item.setUnitPrice(unitPrice == null ? null : new BigDecimal(unitPrice));
        item.setTaxRate(taxRate == null ? null : new BigDecimal(taxRate));
        return item;
    }

    private PurchaseReceipt receipt(int arrival, int qualified)
    {
        return receiptWith(receiptItem(arrival, qualified));
    }

    private PurchaseReceipt receiptWith(PurchaseReceiptItem... items)
    {
        PurchaseReceipt receipt = new PurchaseReceipt();
        receipt.setPoId(2L);
        receipt.setSupplierId(9L);
        receipt.setReceiptDate(RECEIPT_DATE);
        receipt.setItems(List.of(items));
        return receipt;
    }

    private PurchaseReceiptItem receiptItem(int arrival, int qualified)
    {
        PurchaseReceiptItem item = new PurchaseReceiptItem();
        item.setPoItemId(1001L);
        item.setArrivalQty(new BigDecimal(arrival));
        item.setQualifiedQty(new BigDecimal(qualified));
        item.setUnqualifiedQty(BigDecimal.ZERO);
        item.setRejectedQty(BigDecimal.ZERO);
        item.setWarehouseId(400L);
        item.setLocationId(300L);
        return item;
    }

    private Material material(String isBatch)
    {
        Material material = new Material();
        material.setId(100L);
        material.setMaterialCode("M100");
        material.setMaterialName("物料100");
        material.setIsBatch(isBatch);
        return material;
    }

    /** 仓库 400 → 库区 200 → 库位 300，层级与启用态满足收货入库校验 */
    private Site site(Long id)
    {
        Site site = new Site();
        site.setId(id);
        site.setStatus("ENABLED");
        if (id == 300L)
        {
            site.setParentId(200L);
            site.setNodePath("/400/200/300");
            site.setSiteName("库位300");
        }
        else if (id == 200L)
        {
            site.setParentId(400L);
            site.setNodePath("/400/200");
            site.setSiteName("库区200");
        }
        else
        {
            site.setParentId(0L);
            site.setNodePath("/400");
            site.setSiteName("仓库400");
        }
        return site;
    }

    private PurchaseReceipt captureReceipt()
    {
        ArgumentCaptor<PurchaseReceipt> captor = ArgumentCaptor.forClass(PurchaseReceipt.class);
        verify(purchaseReceiptMapper).insert(captor.capture());
        return captor.getValue();
    }

    private List<PurchaseReceiptItem> captureItems(int count)
    {
        ArgumentCaptor<PurchaseReceiptItem> captor = ArgumentCaptor.forClass(PurchaseReceiptItem.class);
        verify(purchaseReceiptItemMapper, org.mockito.Mockito.times(count)).insert(captor.capture());
        return captor.getAllValues();
    }

    /** 落库值断言：值与精度都对（金额 2 位、单价 6 位、汇率 6 位），杜绝 scale 漂移 */
    private void assertAmount(String expected, BigDecimal actual)
    {
        assertTrue(actual != null && new BigDecimal(expected).compareTo(actual) == 0,
                "expected " + expected + " but was " + actual);
        int expectedScale = new BigDecimal(expected).scale();
        if (expectedScale > 0)
        {
            assertEquals(expectedScale, actual.scale(), "落库精度应为 " + expectedScale + " 位，实际 " + actual.scale());
        }
    }
}
