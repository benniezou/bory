package com.bory.production.service.impl;

import java.lang.reflect.Field;
import java.math.BigDecimal;

import com.bory.common.exception.ServiceException;
import com.bory.inventory.service.IStockReceiptService;
import com.bory.production.domain.ProductionOrder;
import com.bory.production.domain.dto.MoCompleteRequest;
import com.bory.production.mapper.ProductionOrderMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 完工入库守卫（BORY-12-0180）：已完工工单重复提交由状态校验拒绝，
 * 容差内重复提交由「累计完工不得超过计划数量」封顶。
 */
class MoCompleteGuardTest
{
    private ProductionOrderMapper moMapper;

    private IStockReceiptService receiptService;

    private ProductionOrderServiceImpl service;

    @BeforeEach
    void setUp()
    {
        moMapper = mock(ProductionOrderMapper.class);
        receiptService = mock(IStockReceiptService.class);
        service = new ProductionOrderServiceImpl();
        inject(service, "moMapper", moMapper);
        inject(service, "receiptService", receiptService);
    }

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

    private static ProductionOrder mo(String planQty, String completedQty, String status)
    {
        ProductionOrder mo = new ProductionOrder();
        mo.setId(1L);
        mo.setMoNo("MO-202612-00001");
        mo.setPlanQty(new BigDecimal(planQty));
        mo.setCompletedQty(new BigDecimal(completedQty));
        mo.setMoStatus(status);
        return mo;
    }

    private static MoCompleteRequest request(String qualified)
    {
        MoCompleteRequest request = new MoCompleteRequest();
        request.setMoId(1L);
        request.setQualifiedQty(new BigDecimal(qualified));
        return request;
    }

    @Test
    void rejectsRepeatCompleteOnCompletedMo()
    {
        when(moMapper.selectByIdForUpdate(1L)).thenReturn(mo("10", "10", "COMPLETED"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.completeMo(request("1"), "tester"));
        assertTrue(ex.getMessage().contains("不允许完工入库"), ex.getMessage());
        verifyNoInteractions(receiptService);
    }

    @Test
    void rejectsCumulativeCompleteOverPlan()
    {
        when(moMapper.selectByIdForUpdate(1L)).thenReturn(mo("10", "8", "PARTIAL_COMPLETED"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.completeMo(request("3"), "tester"));
        assertTrue(ex.getMessage().contains("累计完工数量"), ex.getMessage());
        assertTrue(ex.getMessage().contains("11"), ex.getMessage());
        assertTrue(ex.getMessage().contains("超过计划数量 10"), ex.getMessage());
        verifyNoInteractions(receiptService);
    }
}
