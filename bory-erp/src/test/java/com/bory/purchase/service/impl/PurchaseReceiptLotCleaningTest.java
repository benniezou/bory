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

import com.bory.common.core.domain.entity.SysUser;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.inventory.domain.dto.InboundCommand;
import com.bory.inventory.domain.dto.InboundLine;
import com.bory.inventory.service.IInventoryPostingService;
import com.bory.material.domain.Material;
import com.bory.material.service.MaterialInfoFiller;
import com.bory.purchase.domain.PurchaseOrder;
import com.bory.purchase.domain.PurchaseOrderItem;
import com.bory.purchase.domain.PurchaseReceipt;
import com.bory.purchase.domain.PurchaseReceiptItem;
import com.bory.gad.site.domain.Site;
import com.bory.gad.site.mapper.SiteMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 采购收货入库批次清洗（BORY-12-0118）：入库侧必须与出库同口径，
 * 以物料主档 is_batch 决定是否保留批次号，非批次物料（含物料缺失）落空串，
 * 避免带批次入库后领料/出库按 lot_no='' 检索不到结存。
 */
class PurchaseReceiptLotCleaningTest
{
    private PurchaseReceiptServiceImpl service;

    private IInventoryPostingService inventoryPostingService;

    @BeforeEach
    void setUp()
    {
        inventoryPostingService = mock(IInventoryPostingService.class);
        MaterialInfoFiller materialInfoFiller = mock(MaterialInfoFiller.class);
        SiteMapper siteMapper = mock(SiteMapper.class);
        service = new PurchaseReceiptServiceImpl();
        inject("inventoryPostingService", inventoryPostingService);
        inject("materialInfoFiller", materialInfoFiller);
        inject("siteMapper", siteMapper);

        when(materialInfoFiller.loadMaterials(any())).thenReturn(Map.of(
                100L, material(100L, "0"),
                101L, material(101L, "1")));
        when(materialInfoFiller.loadUnitNames(any())).thenReturn(Map.of(500L, "PCS"));
        Site location = new Site();
        location.setId(300L);
        location.setParentId(200L);
        location.setStatus("ENABLED");
        when(siteMapper.selectById(anyLong())).thenReturn(location);

        SysUser sysUser = new SysUser();
        sysUser.setUserName("tester");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(new LoginUser(1L, null, sysUser, Set.of()), null));
    }

    @AfterEach
    void tearDown()
    {
        SecurityContextHolder.clearContext();
    }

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

    private Material material(Long id, String isBatch)
    {
        Material material = new Material();
        material.setId(id);
        material.setMaterialCode("M" + id);
        material.setMaterialName("物料" + id);
        material.setIsBatch(isBatch);
        return material;
    }

    private Object receiptLineWithBatch(Long materialId, String batchNo)
    {
        PurchaseReceiptItem item = new PurchaseReceiptItem();
        item.setId(1L);
        item.setLineNo(10);
        item.setMaterialId(materialId);
        item.setUnitId(500L);
        item.setLocationId(300L);
        item.setWarehouseId(400L);
        item.setBatchNo(batchNo);
        try
        {
            Class<?> recordType = Class.forName(
                    "com.bory.purchase.service.impl.PurchaseReceiptServiceImpl$ReceiptLine");
            Constructor<?> ctor = recordType.getDeclaredConstructor(PurchaseReceiptItem.class,
                    PurchaseOrderItem.class, BigDecimal.class, BigDecimal.class);
            ctor.setAccessible(true);
            return ctor.newInstance(item, null, new BigDecimal("5"), new BigDecimal("5"));
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException(e);
        }
    }

    private InboundLine postInventorySingle(Object line)
    {
        PurchaseReceipt receipt = new PurchaseReceipt();
        receipt.setId(1L);
        receipt.setReceiptNo("GR20261212001");
        receipt.setSupplierId(9L);
        receipt.setReceiptDate(LocalDate.of(2026, 12, 12));
        PurchaseOrder order = new PurchaseOrder();
        order.setId(2L);
        order.setPoNo("PO20261212001");
        try
        {
            Method m = PurchaseReceiptServiceImpl.class.getDeclaredMethod("postInventory",
                    PurchaseReceipt.class, List.class, PurchaseOrder.class);
            m.setAccessible(true);
            m.invoke(service, receipt, List.of(line), order);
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
        verify(inventoryPostingService).postInbound(captor.capture());
        return captor.getValue().getLines().get(0);
    }

    @Test
    void nonBatchMaterialInboundClearsLotNo()
    {
        InboundLine inbound = postInventorySingle(receiptLineWithBatch(100L, "LOT-A"));
        assertEquals("", inbound.getLotNo(), "非批次物料入库必须清洗批次为空串，与出库口径一致");
    }

    @Test
    void batchMaterialInboundKeepsTrimmedLotNo()
    {
        InboundLine inbound = postInventorySingle(receiptLineWithBatch(101L, " LOT-B "));
        assertEquals("LOT-B", inbound.getLotNo(), "批次物料应保留批次号并 trim");
    }

    @Test
    void missingMaterialInboundClearsLotNo()
    {
        InboundLine inbound = postInventorySingle(receiptLineWithBatch(102L, "LOT-C"));
        assertEquals("", inbound.getLotNo(), "物料主档缺失按非批次处理，与参照实现判定写法一致");
    }
}
