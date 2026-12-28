package com.bory.purchase.service.impl;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

import com.bory.common.exception.ServiceException;
import com.bory.purchase.domain.PurchaseOrder;
import com.bory.scm.supplier.control.ScmSupplierControlBizType;
import com.bory.scm.supplier.control.ScmSupplierControlDecision;
import com.bory.scm.supplier.control.ScmSupplierControlResult;
import com.bory.scm.supplier.control.service.IScmSupplierControlGuard;
import com.bory.scm.supplier.control.support.ScmSupplierControlModeSupport;
import com.bory.scm.supplier.domain.Supplier;
import com.bory.scm.supplier.service.ISupplierService;
import com.bory.system.service.IConfigService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * N-226-05 采购闸门五态×两模式回归（G-05a 批准矩阵）：
 * OBSERVE 全态零行为变化且旧双检（存在 + status=0）全量保留；
 * ENFORCE 仅 BLOCKED / MAPPING_MISSING 阻断，NOT_BLOCKED 跳过启用检但保留存在检。
 */
class PurchaseOrderSupplierControlGateTest
{
    private ISupplierService supplierService;

    private IScmSupplierControlGuard controlGuard;

    private IConfigService configService;

    private PurchaseOrderServiceImpl service;

    private void setUpWithMode(String rawMode)
    {
        supplierService = mock(ISupplierService.class);
        controlGuard = mock(IScmSupplierControlGuard.class);
        configService = mock(IConfigService.class);
        when(configService.selectConfigByKey(ScmSupplierControlModeSupport.CONFIG_KEY))
                .thenReturn(rawMode);
        service = new PurchaseOrderServiceImpl();
        inject("supplierService", supplierService);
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

    private void invokeAssert(Long supplierId)
    {
        PurchaseOrder order = new PurchaseOrder();
        order.setSupplierId(supplierId);
        try
        {
            Method method = PurchaseOrderServiceImpl.class
                    .getDeclaredMethod("assertSupplierPurchasable", PurchaseOrder.class, String.class);
            method.setAccessible(true);
            method.invoke(service, order, "unit_test_entry");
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

    private Supplier supplier(String status)
    {
        Supplier supplier = new Supplier();
        supplier.setId(9L);
        supplier.setSupplierName("测试供应商");
        supplier.setStatus(status);
        return supplier;
    }

    private void stubDecision(ScmSupplierControlDecision decision)
    {
        when(controlGuard.decide(anyLong(), any()))
                .thenReturn(ScmSupplierControlResult.of(decision, decision.name() + " 原因"));
    }

    // ==== OBSERVE：零行为变化 ====

    @Test
    void observeModeAllFiveStatesKeepLegacyDoubleCheck()
    {
        for (ScmSupplierControlDecision decision : ScmSupplierControlDecision.values())
        {
            setUpWithMode("OBSERVE");
            when(supplierService.selectSupplierById(9L)).thenReturn(supplier("1"));
            stubDecision(decision);
            ServiceException ex = assertThrows(ServiceException.class, () -> invokeAssert(9L),
                    decision + " 在 OBSERVE 下停用供应商必须仍被旧闸门拒绝");
            assertTrue(ex.getMessage().contains("已停用"),
                    decision + " 不得因 guard 决策跳过旧双检: " + ex.getMessage());
        }
    }

    @Test
    void observeModeEnabledSupplierNeverRejected()
    {
        for (ScmSupplierControlDecision decision : ScmSupplierControlDecision.values())
        {
            setUpWithMode("OBSERVE");
            when(supplierService.selectSupplierById(9L)).thenReturn(supplier("0"));
            stubDecision(decision);
            assertDoesNotThrow(() -> invokeAssert(9L), decision + " 在 OBSERVE 不得新增拒绝");
        }
    }

    @Test
    void missingConfigBehavesAsObserve()
    {
        setUpWithMode(null);
        when(supplierService.selectSupplierById(9L)).thenReturn(supplier("0"));
        stubDecision(ScmSupplierControlDecision.BLOCKED);
        assertDoesNotThrow(() -> invokeAssert(9L));
    }

    @Test
    void guardFailureFallsBackToLegacyGate()
    {
        setUpWithMode("ENFORCE");
        when(supplierService.selectSupplierById(9L)).thenReturn(supplier("1"));
        when(controlGuard.decide(anyLong(), any())).thenThrow(new IllegalStateException("db exploded"));
        ServiceException ex = assertThrows(ServiceException.class, () -> invokeAssert(9L));
        assertTrue(ex.getMessage().contains("已停用"), "守卫异常必须落回旧闸门而非放行");
    }

    // ==== ENFORCE：批准矩阵 ====

    @Test
    void enforceBlockedAndMissingRejectEnabledSupplier()
    {
        for (ScmSupplierControlDecision decision
                : new ScmSupplierControlDecision[] { ScmSupplierControlDecision.BLOCKED,
                        ScmSupplierControlDecision.MAPPING_MISSING })
        {
            setUpWithMode("ENFORCE");
            when(supplierService.selectSupplierById(9L)).thenReturn(supplier("0"));
            stubDecision(decision);
            ServiceException ex = assertThrows(ServiceException.class, () -> invokeAssert(9L),
                    decision + " 在 ENFORCE 必须阻断");
            assertTrue(ex.getMessage().contains("SCM 管控拦截"), ex.getMessage());
            assertTrue(ex.getMessage().contains(decision.name()), "拦截原因须透传: " + ex.getMessage());
        }
    }

    @Test
    void enforceNotBlockedSkipsLegacyStatusKeepsExistence()
    {
        setUpWithMode("ENFORCE");
        when(supplierService.selectSupplierById(9L)).thenReturn(supplier("1"));
        stubDecision(ScmSupplierControlDecision.NOT_BLOCKED);
        assertDoesNotThrow(() -> invokeAssert(9L), "SCM 已接管且无限制时应跳过旧启用检");

        when(supplierService.selectSupplierById(9L)).thenReturn(null);
        assertThrows(ServiceException.class, () -> invokeAssert(9L), "存在性检任何模式都不得跳过");
    }

    @Test
    void enforcePendingAndLegacyOnlyKeepLegacyGate()
    {
        for (ScmSupplierControlDecision decision
                : new ScmSupplierControlDecision[] { ScmSupplierControlDecision.MAPPING_PENDING,
                        ScmSupplierControlDecision.LEGACY_ONLY })
        {
            setUpWithMode("ENFORCE");
            when(supplierService.selectSupplierById(9L)).thenReturn(supplier("1"));
            stubDecision(decision);
            ServiceException ex = assertThrows(ServiceException.class, () -> invokeAssert(9L),
                    decision + " 在 ENFORCE 仍走旧闸门");
            assertTrue(ex.getMessage().contains("已停用"), ex.getMessage());

            when(supplierService.selectSupplierById(9L)).thenReturn(supplier("0"));
            assertDoesNotThrow(() -> invokeAssert(9L));
        }
    }

    // ==== 调用契约 ====

    @Test
    void guardCalledWithLegacyIdAndPurchaseBizType()
    {
        setUpWithMode("OBSERVE");
        when(supplierService.selectSupplierById(123L)).thenReturn(supplier("0"));
        stubDecision(ScmSupplierControlDecision.NOT_BLOCKED);
        invokeAssert(123L);
        ArgumentCaptor<Long> idCaptor = ArgumentCaptor.forClass(Long.class);
        ArgumentCaptor<ScmSupplierControlBizType> bizCaptor =
                ArgumentCaptor.forClass(ScmSupplierControlBizType.class);
        verify(controlGuard).decide(idCaptor.capture(), bizCaptor.capture());
        assertEquals(123L, idCaptor.getValue());
        assertEquals(ScmSupplierControlBizType.PURCHASE, bizCaptor.getValue());
    }

    @Test
    void deletedSupplierRejectedBeforeGuard()
    {
        setUpWithMode("ENFORCE");
        when(supplierService.selectSupplierById(9L)).thenReturn(null);
        ServiceException ex = assertThrows(ServiceException.class, () -> invokeAssert(9L));
        assertTrue(ex.getMessage().contains("供应商不存在或已删除"));
        verify(controlGuard, org.mockito.Mockito.never()).decide(any(), any());
    }
}
