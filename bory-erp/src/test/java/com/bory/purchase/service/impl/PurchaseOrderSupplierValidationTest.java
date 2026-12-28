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
import com.bory.scm.supplier.control.ScmSupplierControlDecision;
import com.bory.scm.supplier.control.ScmSupplierControlResult;
import com.bory.scm.supplier.control.service.IScmSupplierControlGuard;
import com.bory.scm.supplier.control.support.ScmSupplierControlModeSupport;
import com.bory.system.service.IConfigService;
import com.bory.scm.supplier.domain.Supplier;
import com.bory.scm.supplier.service.ISupplierService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 采购订单 normalize 的供应商校验（BORY-12-0141）：供应商必须存在且为启用态，
 * 建单/改单共用同一校验；缺失供应商在快照前拦截。
 */
class PurchaseOrderSupplierValidationTest
{
    private ISupplierService supplierService;

    private MaterialInfoFiller materialInfoFiller;

    private IScmSupplierControlGuard controlGuard;

    private IConfigService configService;

    private PurchaseOrderServiceImpl service;

    @BeforeEach
    void setUp()
    {
        supplierService = mock(ISupplierService.class);
        materialInfoFiller = mock(MaterialInfoFiller.class);
        controlGuard = mock(IScmSupplierControlGuard.class);
        configService = mock(IConfigService.class);
        service = new PurchaseOrderServiceImpl();
        inject("supplierService", supplierService);
        inject("materialInfoFiller", materialInfoFiller);
        inject("supplierControlGuard", controlGuard);
        inject("controlModeSupport", new ScmSupplierControlModeSupport(configService));
    }

    private void inject(String field, Object value)
    {
        try
        {
            Field f = PurchaseOrderServiceImpl.class.getDeclaredField(field);
            f.setAccessible(true);
            f.set(service, value);
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException(e);
        }
    }

    private PurchaseOrder order(Long supplierId)
    {
        PurchaseOrderItem item = new PurchaseOrderItem();
        item.setMaterialId(500L);
        item.setOrderQty(new BigDecimal("10"));
        item.setUnitPrice(new BigDecimal("5.00"));
        PurchaseOrder order = new PurchaseOrder();
        order.setSupplierId(supplierId);
        order.setItems(new ArrayList<>(List.of(item)));
        return order;
    }

    private Material normalMaterial()
    {
        Material material = new Material();
        material.setId(500L);
        material.setMaterialCode("M-500");
        material.setStatus("0");
        return material;
    }

    private Supplier supplier(Long id, String name, String status)
    {
        Supplier supplier = new Supplier();
        supplier.setId(id);
        supplier.setSupplierName(name);
        supplier.setStatus(status);
        return supplier;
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
    void missingSupplierIdRejected()
    {
        ServiceException ex = assertThrows(ServiceException.class, () -> invokeNormalize(order(null)));
        assertTrue(ex.getMessage().contains("供应商不能为空"));
    }

    @Test
    void deletedSupplierRejected()
    {
        when(supplierService.selectSupplierById(9L)).thenReturn(null);
        ServiceException ex = assertThrows(ServiceException.class, () -> invokeNormalize(order(9L)));
        assertTrue(ex.getMessage().contains("供应商不存在或已删除"));
    }

    @Test
    void disabledSupplierRejected()
    {
        when(supplierService.selectSupplierById(9L)).thenReturn(supplier(9L, "停用供应商", "1"));
        ServiceException ex = assertThrows(ServiceException.class, () -> invokeNormalize(order(9L)));
        assertTrue(ex.getMessage().contains("已停用，不允许采购"));
    }

    @Test
    void enabledSupplierAccepted()
    {
        when(supplierService.selectSupplierById(9L)).thenReturn(supplier(9L, "正常供应商", "0"));
        when(materialInfoFiller.loadMaterials(any())).thenReturn(Map.of(500L, normalMaterial()));
        List<PurchaseOrderItem> items = invokeNormalize(order(9L));
        assertEquals(1, items.size());
        assertEquals(new BigDecimal("50.00"), items.get(0).getTotalAmount());
    }

    @Test
    void enforceModeBlockedSupplierRejectedInNormalize()
    {
        when(configService.selectConfigByKey(ScmSupplierControlModeSupport.CONFIG_KEY)).thenReturn("ENFORCE");
        when(controlGuard.decide(anyLong(), any()))
                .thenReturn(ScmSupplierControlResult.of(ScmSupplierControlDecision.BLOCKED, "暂停合作"));
        when(supplierService.selectSupplierById(9L)).thenReturn(supplier(9L, "正常供应商", "0"));
        ServiceException ex = assertThrows(ServiceException.class, () -> invokeNormalize(order(9L)));
        assertTrue(ex.getMessage().contains("SCM 管控拦截"), ex.getMessage());
    }

    @Test
    void observeModeMissingMappingNeverRejectsEnabledSupplierInNormalize()
    {
        when(controlGuard.decide(anyLong(), any()))
                .thenReturn(ScmSupplierControlResult.of(ScmSupplierControlDecision.MAPPING_MISSING, "查无映射"));
        when(supplierService.selectSupplierById(9L)).thenReturn(supplier(9L, "正常供应商", "0"));
        when(materialInfoFiller.loadMaterials(any())).thenReturn(Map.of(500L, normalMaterial()));
        List<PurchaseOrderItem> items = invokeNormalize(order(9L));
        assertEquals(1, items.size());
    }
}
