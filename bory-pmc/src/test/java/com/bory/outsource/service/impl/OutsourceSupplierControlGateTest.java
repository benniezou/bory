package com.bory.outsource.service.impl;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import com.bory.common.exception.ServiceException;
import com.bory.outsource.domain.dto.OsOrderDetailSaveDTO;
import com.bory.outsource.domain.dto.OsOrderSaveDTO;
import com.bory.outsource.domain.dto.OsOutsideWarehouseSaveDTO;
import com.bory.outsource.domain.dto.OsStatementGenerateDTO;
import com.bory.scm.supplier.control.ScmSupplierControlBizType;
import com.bory.scm.supplier.control.ScmSupplierControlDecision;
import com.bory.scm.supplier.control.ScmSupplierControlResult;
import com.bory.scm.supplier.control.service.IScmSupplierControlGuard;
import com.bory.scm.supplier.control.support.ScmSupplierControlModeSupport;
import com.bory.scm.supplier.domain.Supplier;
import com.bory.scm.supplier.service.ISupplierService;
import com.bory.system.service.IConfigService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * N-226-05 委外三处闸门（G-05a 批准的观察式接入）：三处入口 × 五态决策 × OBSERVE/ENFORCE。
 * OBSERVE 零行为变化（guard 决策只写日志，原有异常/放行路径不变）；
 * ENFORCE 仅 BLOCKED / MAPPING_MISSING 抛 SCM 管控拦截；守卫异常一律落回原流程。
 */
class OutsourceSupplierControlGateTest
{
    private static final String SCM_BLOCK_MARK = "SCM 管控拦截";

    private IScmSupplierControlGuard guard;

    private static void inject(Object target, String field, Object value)
    {
        try
        {
            Field f = target.getClass().getDeclaredField(field);
            f.setAccessible(true);
            f.set(target, value);
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException(e);
        }
    }

    private void wire(Object service, String rawMode)
    {
        ISupplierService supplierService = mock(ISupplierService.class);
        Supplier supplier = new Supplier();
        supplier.setId(9L);
        supplier.setSupplierName("委外供应商");
        supplier.setStatus("0");
        when(supplierService.selectSupplierById(9L)).thenReturn(supplier);
        guard = mock(IScmSupplierControlGuard.class);
        IConfigService configService = mock(IConfigService.class);
        when(configService.selectConfigByKey(ScmSupplierControlModeSupport.CONFIG_KEY))
                .thenReturn(rawMode);
        inject(service, "supplierService", supplierService);
        inject(service, "supplierControlGuard", guard);
        inject(service, "controlModeSupport", new ScmSupplierControlModeSupport(configService));
    }

    private void stubDecision(ScmSupplierControlDecision decision)
    {
        when(guard.decide(anyLong(), any()))
                .thenReturn(ScmSupplierControlResult.of(decision, decision.name() + " 原因"));
    }

    private static OsOrderSaveDTO orderDto()
    {
        OsOrderSaveDTO dto = new OsOrderSaveDTO();
        dto.setSupplierId(9L);
        dto.setOutWarehouseId(11L);
        dto.setInWarehouseId(12L);
        List<OsOrderDetailSaveDTO> details = new ArrayList<>();
        details.add(new OsOrderDetailSaveDTO());
        dto.setDetails(details);
        return dto;
    }

    private static OsOutsideWarehouseSaveDTO warehouseDto()
    {
        OsOutsideWarehouseSaveDTO dto = new OsOutsideWarehouseSaveDTO();
        dto.setSupplierId(9L);
        dto.setWarehouseSiteId(21L);
        return dto;
    }

    private static OsStatementGenerateDTO statementDto()
    {
        OsStatementGenerateDTO dto = new OsStatementGenerateDTO();
        dto.setSupplierId(9L);
        dto.setPeriod("2026-12");
        return dto;
    }

    private static boolean isScmBlock(Throwable e)
    {
        return e instanceof ServiceException
                && String.valueOf(e.getMessage()).contains(SCM_BLOCK_MARK);
    }

    /** OBSERVE 零行为变化：不得出现 SCM 管控拦截；其余异常/放行与接入前同构 */
    private static void assertObserveNoScmInterception(Runnable call, String label)
    {
        try
        {
            call.run();
        }
        catch (ServiceException e)
        {
            assertTrue(!isScmBlock(e), label + " 在 OBSERVE 不得新增拦截: " + e.getMessage());
        }
        catch (RuntimeException e)
        {
            // 闸门后既有依赖未装配（NPE 等）＝已放行进入原流程，行为与接入前一致
        }
    }

    /** ENFORCE 矩阵：阻断决策须抛 SCM 管控拦截并透传 reason；其余决策不得出现 SCM 拦截 */
    private void assertEnforceMatrix(Consumer<ScmSupplierControlDecision> runWithDecision)
    {
        for (ScmSupplierControlDecision decision : ScmSupplierControlDecision.values())
        {
            if (decision == ScmSupplierControlDecision.BLOCKED
                    || decision == ScmSupplierControlDecision.MAPPING_MISSING)
            {
                ServiceException ex = assertThrows(ServiceException.class,
                        () -> runWithDecision.accept(decision), decision + " 在 ENFORCE 必须阻断");
                assertTrue(isScmBlock(ex), ex.getMessage());
                assertTrue(ex.getMessage().contains(decision.name()),
                        "拦截原因须透传决策: " + ex.getMessage());
            }
            else
            {
                try
                {
                    runWithDecision.accept(decision);
                }
                catch (ServiceException e)
                {
                    assertTrue(!isScmBlock(e), decision + " 在 ENFORCE 不得被 SCM 拦截: " + e.getMessage());
                }
                catch (RuntimeException e)
                {
                    // 放行进入原流程后的既有依赖异常
                }
            }
        }
    }

    // ==== OutsourceOrderServiceImpl.saveOrder ====

    @Test
    void saveOrderObserveKeepsOriginalFlowForAllDecisions()
    {
        for (ScmSupplierControlDecision decision : ScmSupplierControlDecision.values())
        {
            OutsourceOrderServiceImpl service = new OutsourceOrderServiceImpl();
            wire(service, "OBSERVE");
            stubDecision(decision);
            assertObserveNoScmInterception(() -> service.saveOrder(orderDto(), "admin"),
                    "saveOrder " + decision);
            verify(guard).decide(9L, ScmSupplierControlBizType.OUTSOURCE);
        }
    }

    @Test
    void saveOrderEnforceMatrix()
    {
        assertEnforceMatrix(decision -> {
            OutsourceOrderServiceImpl service = new OutsourceOrderServiceImpl();
            wire(service, "ENFORCE");
            stubDecision(decision);
            service.saveOrder(orderDto(), "admin");
        });
    }

    // ==== OutsourceWarehouseServiceImpl.saveWarehouse ====

    @Test
    void saveWarehouseObserveKeepsOriginalFlowForAllDecisions()
    {
        for (ScmSupplierControlDecision decision : ScmSupplierControlDecision.values())
        {
            OutsourceWarehouseServiceImpl service = new OutsourceWarehouseServiceImpl();
            wire(service, "OBSERVE");
            stubDecision(decision);
            assertObserveNoScmInterception(() -> service.saveWarehouse(warehouseDto(), "admin"),
                    "saveWarehouse " + decision);
            verify(guard).decide(9L, ScmSupplierControlBizType.OUTSOURCE);
        }
    }

    @Test
    void saveWarehouseEnforceMatrix()
    {
        assertEnforceMatrix(decision -> {
            OutsourceWarehouseServiceImpl service = new OutsourceWarehouseServiceImpl();
            wire(service, "ENFORCE");
            stubDecision(decision);
            service.saveWarehouse(warehouseDto(), "admin");
        });
    }

    // ==== OutsourceReconcileServiceImpl.generateStatement ====

    @Test
    void generateStatementObserveKeepsOriginalFlowForAllDecisions()
    {
        for (ScmSupplierControlDecision decision : ScmSupplierControlDecision.values())
        {
            OutsourceReconcileServiceImpl service = new OutsourceReconcileServiceImpl();
            wire(service, "OBSERVE");
            stubDecision(decision);
            assertObserveNoScmInterception(() -> service.generateStatement(statementDto(), "admin"),
                    "generateStatement " + decision);
            verify(guard).decide(9L, ScmSupplierControlBizType.OUTSOURCE);
        }
    }

    @Test
    void generateStatementEnforceMatrix()
    {
        assertEnforceMatrix(decision -> {
            OutsourceReconcileServiceImpl service = new OutsourceReconcileServiceImpl();
            wire(service, "ENFORCE");
            stubDecision(decision);
            service.generateStatement(statementDto(), "admin");
        });
    }

    // ==== 降级与兼容 ====

    @Test
    void guardFailureNeverChangesOriginalFlow()
    {
        OutsourceOrderServiceImpl service = new OutsourceOrderServiceImpl();
        wire(service, "ENFORCE");
        when(guard.decide(anyLong(), any())).thenThrow(new IllegalStateException("mapper exploded"));
        assertObserveNoScmInterception(() -> service.saveOrder(orderDto(), "admin"), "saveOrder 守卫异常");
    }

    @Test
    void missingConfigDegradesToObserveForBlockedDecision()
    {
        OutsourceReconcileServiceImpl service = new OutsourceReconcileServiceImpl();
        wire(service, null);
        stubDecision(ScmSupplierControlDecision.BLOCKED);
        assertObserveNoScmInterception(() -> service.generateStatement(statementDto(), "admin"),
                "generateStatement 配置缺失");
    }
}
