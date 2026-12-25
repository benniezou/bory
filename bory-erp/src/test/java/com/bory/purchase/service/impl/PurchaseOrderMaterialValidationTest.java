package com.bory.purchase.service.impl;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.bory.common.exception.ServiceException;
import com.bory.material.domain.Material;
import com.bory.material.service.MaterialInfoFiller;
import com.bory.purchase.domain.PurchaseOrder;
import com.bory.purchase.domain.PurchaseOrderItem;
import com.bory.scm.supplier.control.service.IScmSupplierControlGuard;
import com.bory.scm.supplier.control.support.ScmSupplierControlModeSupport;
import com.bory.system.service.IConfigService;
import com.bory.scm.supplier.domain.Supplier;
import com.bory.scm.supplier.service.ISupplierService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 采购订单 normalize 的物料校验：物料必须存在且为正常态（与销售/库存同口径），
 * 停用/淘汰物料不允许建单或改单。
 */
class PurchaseOrderMaterialValidationTest
{
    private MaterialInfoFiller materialInfoFiller;

    private PurchaseOrderServiceImpl service;

    @BeforeEach
    void setUp()
    {
        materialInfoFiller = mock(MaterialInfoFiller.class);
        IScmSupplierControlGuard controlGuard = mock(IScmSupplierControlGuard.class);
        // normalize 先校验供应商再校验物料：这里固定一个启用态供应商，聚焦物料口径
        ISupplierService supplierService = mock(ISupplierService.class);
        Supplier supplier = new Supplier();
        supplier.setId(9L);
        supplier.setSupplierName("测试供应商");
        supplier.setStatus("0");
        when(supplierService.selectSupplierById(9L)).thenReturn(supplier);
        service = new PurchaseOrderServiceImpl();
        try
        {
            Field f = PurchaseOrderServiceImpl.class.getDeclaredField("materialInfoFiller");
            f.setAccessible(true);
            f.set(service, materialInfoFiller);
            Field s = PurchaseOrderServiceImpl.class.getDeclaredField("supplierService");
            s.setAccessible(true);
            s.set(service, supplierService);
            Field g = PurchaseOrderServiceImpl.class.getDeclaredField("supplierControlGuard");
            g.setAccessible(true);
            g.set(service, controlGuard);
            Field m = PurchaseOrderServiceImpl.class.getDeclaredField("controlModeSupport");
            m.setAccessible(true);
            m.set(service, new ScmSupplierControlModeSupport(mock(IConfigService.class)));
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException(e);
        }
    }

    private PurchaseOrder order(Long materialId)
    {
        PurchaseOrderItem item = new PurchaseOrderItem();
        item.setMaterialId(materialId);
        item.setOrderQty(new BigDecimal("10"));
        item.setUnitPrice(new BigDecimal("5.00"));
        PurchaseOrder order = new PurchaseOrder();
        order.setSupplierId(9L);
        order.setItems(new ArrayList<>(List.of(item)));
        return order;
    }

    private Material material(Long id, String code, String status)
    {
        Material material = new Material();
        material.setId(id);
        material.setMaterialCode(code);
        material.setStatus(status);
        return material;
    }

    @SuppressWarnings("unchecked")
    private List<PurchaseOrderItem> invokeNormalize(PurchaseOrder order)
    {
        try
        {
            Method method = PurchaseOrderServiceImpl.class.getDeclaredMethod("normalize", PurchaseOrder.class);
            method.setAccessible(true);
            return (List<PurchaseOrderItem>) method.invoke(service, order);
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
    }

    @Test
    void missingMaterialRejected()
    {
        when(materialInfoFiller.loadMaterials(any())).thenReturn(Map.of());
        ServiceException ex = assertThrows(ServiceException.class, () -> invokeNormalize(order(500L)));
        assertTrue(ex.getMessage().contains("第 1 行物料不存在或已删除"));
    }

    @Test
    void disabledMaterialRejected()
    {
        when(materialInfoFiller.loadMaterials(any()))
                .thenReturn(Map.of(500L, material(500L, "M-500", "1")));
        ServiceException ex = assertThrows(ServiceException.class, () -> invokeNormalize(order(500L)));
        assertTrue(ex.getMessage().contains("已停用或淘汰，不允许采购"));
    }

    @Test
    void normalMaterialAccepted()
    {
        when(materialInfoFiller.loadMaterials(any()))
                .thenReturn(Map.of(500L, material(500L, "M-500", "0")));
        List<PurchaseOrderItem> items = invokeNormalize(order(500L));
        assertEquals(1, items.size());
        assertNotNull(items.get(0).getTotalAmount());
        assertEquals(new BigDecimal("50.00"), items.get(0).getTotalAmount());
    }
}
