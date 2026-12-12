package com.bory.purchase.service.support;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import com.bory.material.domain.Material;
import com.bory.material.service.MaterialInfoFiller;
import com.bory.purchase.domain.PurchaseOrder;
import com.bory.purchase.domain.PurchaseOrderItem;
import com.bory.purchase.domain.PurchaseReceipt;
import com.bory.purchase.domain.PurchaseReceiptItem;
import com.bory.supplier.domain.Supplier;
import com.bory.supplier.service.ISupplierService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 采购快照口径：写单时以主档覆盖入参，查询回填只补空值，不覆盖单据已固化的历史编码/名称。
 */
@ExtendWith(MockitoExtension.class)
class PurchaseInfoFillerTest
{
    @Mock
    private MaterialInfoFiller materialInfoFiller;

    @Mock
    private ISupplierService supplierService;

    @InjectMocks
    private PurchaseInfoFiller filler;

    @Test
    void snapshotOrderOverwritesClientSuppliedSupplier()
    {
        PurchaseOrder order = new PurchaseOrder();
        order.setSupplierId(1L);
        order.setSupplierCode("FAKE");
        order.setSupplierName("伪造供应商");
        when(supplierService.selectSupplierByIds(any())).thenReturn(List.of(supplier(1L, "SUP-1", "供应商一")));

        filler.snapshotOrder(order);

        assertEquals("SUP-1", order.getSupplierCode());
        assertEquals("供应商一", order.getSupplierName());
    }

    @Test
    void snapshotOrderItemsOverwritesClientSuppliedMaterial()
    {
        PurchaseOrderItem item = new PurchaseOrderItem();
        item.setMaterialId(2L);
        item.setMaterialCode("FAKE");
        item.setMaterialName("伪造物料");
        when(materialInfoFiller.loadMaterials(any())).thenReturn(Map.of(2L, material(2L, "M-1", "物料一", "SPEC-1")));

        filler.snapshotOrderItems(List.of(item));

        assertEquals("M-1", item.getMaterialCode());
        assertEquals("物料一", item.getMaterialName());
    }

    @Test
    void fillOrdersKeepsExistingSnapshotWhenMasterRenamed()
    {
        PurchaseOrder order = new PurchaseOrder();
        order.setSupplierId(1L);
        order.setSupplierCode("SUP-OLD");
        order.setSupplierName("旧名称");
        when(supplierService.selectSupplierByIds(any())).thenReturn(List.of(supplier(1L, "SUP-NEW", "新名称")));

        filler.fillOrders(List.of(order));

        assertEquals("SUP-OLD", order.getSupplierCode());
        assertEquals("旧名称", order.getSupplierName());
    }

    @Test
    void fillOrderItemsFillsBlankSnapshotWithoutOverwritingExisting()
    {
        PurchaseOrderItem existing = new PurchaseOrderItem();
        existing.setMaterialId(2L);
        existing.setUnitId(9L);
        existing.setMaterialCode("M-OLD");
        existing.setMaterialName("旧物料名");
        PurchaseOrderItem blank = new PurchaseOrderItem();
        blank.setMaterialId(2L);
        blank.setUnitId(9L);
        when(materialInfoFiller.loadMaterials(any())).thenReturn(Map.of(2L, material(2L, "M-NEW", "新物料名", "SPEC-NEW")));
        when(materialInfoFiller.loadUnitNames(any())).thenReturn(Map.of(9L, "个"));

        filler.fillOrderItems(List.of(existing, blank));

        assertEquals("M-OLD", existing.getMaterialCode());
        assertEquals("旧物料名", existing.getMaterialName());
        assertEquals("SPEC-NEW", existing.getSpecModel());
        assertEquals("M-NEW", blank.getMaterialCode());
        assertEquals("新物料名", blank.getMaterialName());
    }

    @Test
    void snapshotReceiptInheritsOrderSnapshotWithoutMasterLookup()
    {
        PurchaseOrder order = new PurchaseOrder();
        order.setSupplierCode("SUP-ORDER");
        order.setSupplierName("订单供应商");
        order.setCurrency("CNY");
        order.setTaxRate(new BigDecimal("13"));
        PurchaseReceipt receipt = new PurchaseReceipt();
        receipt.setSupplierId(1L);

        filler.snapshotReceipt(receipt, order);

        assertEquals("SUP-ORDER", receipt.getSupplierCode());
        assertEquals("订单供应商", receipt.getSupplierName());
        assertEquals("CNY", receipt.getCurrency());
        assertEquals(0, BigDecimal.ONE.compareTo(receipt.getExchangeRate()));
        assertEquals(new BigDecimal("13"), receipt.getTaxRate());
        verify(supplierService, never()).selectSupplierByIds(any());
    }

    @Test
    void snapshotReceiptItemsPrefersOrderItemSnapshotAndFallsBackToMaster()
    {
        PurchaseOrderItem orderItem = new PurchaseOrderItem();
        orderItem.setId(11L);
        orderItem.setMaterialId(2L);
        orderItem.setMaterialCode("M-ORDER");
        orderItem.setMaterialName("订单物料");
        PurchaseReceiptItem fromOrder = new PurchaseReceiptItem();
        fromOrder.setPoItemId(11L);
        fromOrder.setMaterialId(2L);
        fromOrder.setMaterialCode("FAKE");
        PurchaseReceiptItem noOrderSnapshot = new PurchaseReceiptItem();
        noOrderSnapshot.setMaterialId(3L);
        when(materialInfoFiller.loadMaterials(any())).thenReturn(Map.of(
                2L, material(2L, "M-NEW", "新物料名", "SPEC"),
                3L, material(3L, "M-3", "物料三", "SPEC-3")));

        filler.snapshotReceiptItems(List.of(fromOrder, noOrderSnapshot), Map.of(11L, orderItem));

        assertEquals("M-ORDER", fromOrder.getMaterialCode());
        assertEquals("订单物料", fromOrder.getMaterialName());
        assertEquals("M-3", noOrderSnapshot.getMaterialCode());
        assertEquals("物料三", noOrderSnapshot.getMaterialName());
    }

    @Test
    void snapshotReceiptItemsConvertsInclusivePriceAndComputesTax()
    {
        PurchaseOrderItem orderItem = new PurchaseOrderItem();
        orderItem.setId(11L);
        orderItem.setMaterialId(2L);
        orderItem.setMaterialCode("M-ORDER");
        orderItem.setMaterialName("订单物料");
        orderItem.setUnitPrice(new BigDecimal("113"));
        orderItem.setTaxRate(new BigDecimal("13"));
        PurchaseReceiptItem item = new PurchaseReceiptItem();
        item.setPoItemId(11L);
        item.setMaterialId(2L);
        item.setQualifiedQty(new BigDecimal("10"));
        when(materialInfoFiller.loadMaterials(any())).thenReturn(Map.of(2L, material(2L, "M-NEW", "新物料名", "SPEC")));

        filler.snapshotReceiptItems(List.of(item), Map.of(11L, orderItem));

        assertEquals(0, new BigDecimal("100.000000").compareTo(item.getPrice()));
        assertEquals(0, new BigDecimal("13").compareTo(item.getTaxRate()));
        assertEquals(0, new BigDecimal("130.00").compareTo(item.getTax()));
        assertEquals(0, new BigDecimal("130.00").compareTo(item.getOtax()));
    }

    @Test
    void snapshotReceiptTotalsSumsQualifiedQtyAndKeepsHeaderIdentity()
    {
        PurchaseReceipt receipt = new PurchaseReceipt();
        PurchaseReceiptItem first = new PurchaseReceiptItem();
        first.setQualifiedQty(new BigDecimal("10"));
        first.setPrice(new BigDecimal("100.000000"));
        first.setTax(new BigDecimal("130.00"));
        PurchaseReceiptItem second = new PurchaseReceiptItem();
        second.setQualifiedQty(new BigDecimal("2"));
        second.setPrice(new BigDecimal("50.500000"));
        second.setTax(new BigDecimal("13.13"));

        filler.snapshotReceiptTotals(receipt, List.of(first, second));

        assertEquals(0, new BigDecimal("1101.00").compareTo(receipt.getUntaxedAmount()));
        assertEquals(0, new BigDecimal("143.13").compareTo(receipt.getTaxAmount()));
        assertEquals(0, new BigDecimal("1244.13").compareTo(receipt.getTotalAmount()));
        assertEquals(0, receipt.getUntaxedAmount().add(receipt.getTaxAmount()).compareTo(receipt.getTotalAmount()));
    }

    private Supplier supplier(Long id, String code, String name)
    {
        Supplier supplier = new Supplier();
        supplier.setId(id);
        supplier.setSupplierCode(code);
        supplier.setSupplierName(name);
        return supplier;
    }

    private Material material(Long id, String code, String name, String specModel)
    {
        Material material = new Material();
        material.setId(id);
        material.setMaterialCode(code);
        material.setMaterialName(name);
        material.setSpecModel(specModel);
        return material;
    }
}
