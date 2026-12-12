package com.bory.production.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.math.BigDecimal;

import com.bory.inventory.service.IInventoryIssueService;
import com.bory.material.domain.MaterialCost;
import com.bory.material.mapper.MaterialCostMapper;
import com.bory.production.domain.ProductionOrder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * 完工入库计价（SM-5.10-002）：标准成本优先，缺失时按实际领料成本 / 计划数量回退。
 */
class MoCompletionCostTest
{
    private MaterialCostMapper materialCostMapper;

    private IInventoryIssueService issueService;

    private ProductionOrderServiceImpl service;

    @BeforeEach
    void setUp()
    {
        materialCostMapper = mock(MaterialCostMapper.class);
        issueService = mock(IInventoryIssueService.class);
        service = new ProductionOrderServiceImpl();
        inject(service, "materialCostMapper", materialCostMapper);
        inject(service, "issueService", issueService);
    }

    @Test
    void usesLatestStandardCostWithoutReadingActualIssues()
    {
        when(materialCostMapper.selectOne(any())).thenReturn(cost("12.345678"));

        BigDecimal result = resolve(mo("100"));

        assertEquals(0, new BigDecimal("12.345678").compareTo(result));
        verifyNoInteractions(issueService);
    }

    @Test
    void fallsBackToActualIssuedCostOverPlanQty()
    {
        when(materialCostMapper.selectOne(any())).thenReturn(null);
        when(issueService.sumPostedMaterialCost(any(), any(), any())).thenReturn(new BigDecimal("1000"));

        BigDecimal result = resolve(mo("100"));

        assertEquals(0, new BigDecimal("10.000000").compareTo(result));
    }

    @Test
    void returnsZeroOnlyWhenNoCostSourceExists()
    {
        when(materialCostMapper.selectOne(any())).thenReturn(null);
        when(issueService.sumPostedMaterialCost(any(), any(), any())).thenReturn(BigDecimal.ZERO);

        BigDecimal result = resolve(mo("100"));

        assertEquals(0, BigDecimal.ZERO.compareTo(result));
    }

    private BigDecimal resolve(ProductionOrder mo)
    {
        try
        {
            Method method = ProductionOrderServiceImpl.class.getDeclaredMethod("resolveCompletionUnitCost",
                    ProductionOrder.class);
            method.setAccessible(true);
            return (BigDecimal) method.invoke(service, mo);
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException(e);
        }
    }

    private static ProductionOrder mo(String planQty)
    {
        ProductionOrder mo = new ProductionOrder();
        mo.setId(1L);
        mo.setProductId(10L);
        mo.setPlanQty(new BigDecimal(planQty));
        return mo;
    }

    private static MaterialCost cost(String unitCost)
    {
        MaterialCost cost = new MaterialCost();
        cost.setUnitCost(new BigDecimal(unitCost));
        return cost;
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
}
