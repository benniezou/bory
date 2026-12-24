package com.bory.mes.production.integration;

import java.lang.reflect.Field;
import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.mes.production.domain.ProductionOrderMaterial;
import com.bory.mes.production.integration.ProductionMaterialReferenceGuard;
import com.bory.mes.production.integration.ProductionSiteReferenceGuard;
import com.bory.mes.production.mapper.ProductionOrderMapper;
import com.bory.mes.production.mapper.ProductionOrderMaterialMapper;
import com.bory.mes.production.mapper.ProductionWorkReportMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 生产侧业务引用守卫：未完结工单用料阻断物料删除/单位变更；
 * 工单/用料/报工任一站点引用阻断地点删除/停用。
 */
class ProductionReferenceGuardsTest
{
    private ProductionOrderMaterialMapper orderMaterialMapper;

    private ProductionOrderMapper orderMapper;

    private ProductionWorkReportMapper reportMapper;

    @BeforeEach
    void setUp()
    {
        // LambdaQueryWrapper.select(列) 在构建期解析列名，需先注册表元数据
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                ProductionOrderMaterial.class);
        orderMaterialMapper = mock(ProductionOrderMaterialMapper.class);
        orderMapper = mock(ProductionOrderMapper.class);
        reportMapper = mock(ProductionWorkReportMapper.class);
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

    @Test
    void materialGuardBlocksOnOpenMo()
    {
        ProductionMaterialReferenceGuard guard = new ProductionMaterialReferenceGuard();
        inject(guard, "materialMapper", orderMaterialMapper);
        inject(guard, "orderMapper", orderMapper);
        ProductionOrderMaterial row = new ProductionOrderMaterial();
        row.setMoId(5L);
        row.setMaterialId(1L);
        when(orderMaterialMapper.selectList(any())).thenReturn(List.of(row));
        when(orderMapper.selectCount(any())).thenReturn(1L);
        assertEquals("存在未完结生产工单用料引用", guard.blockingReason(List.of(1L)));

        when(orderMapper.selectCount(any())).thenReturn(0L);
        assertNull(guard.blockingReason(List.of(1L)));
    }

    @Test
    void materialGuardSkipsWhenNoRows()
    {
        ProductionMaterialReferenceGuard guard = new ProductionMaterialReferenceGuard();
        inject(guard, "materialMapper", orderMaterialMapper);
        inject(guard, "orderMapper", orderMapper);
        when(orderMaterialMapper.selectList(any())).thenReturn(List.of());
        assertNull(guard.blockingReason(List.of(1L)));
    }

    @Test
    void siteGuardChecksOrdersFirst()
    {
        ProductionSiteReferenceGuard guard = new ProductionSiteReferenceGuard();
        inject(guard, "orderMapper", orderMapper);
        inject(guard, "materialMapper", orderMaterialMapper);
        inject(guard, "reportMapper", reportMapper);
        when(orderMapper.selectCount(any())).thenReturn(1L);
        assertEquals("生产工单站点引用（车间/目标仓库/库区/库位）", guard.blockingReason(30L));
    }

    @Test
    void siteGuardFallsThroughToMaterialAndReport()
    {
        ProductionSiteReferenceGuard guard = new ProductionSiteReferenceGuard();
        inject(guard, "orderMapper", orderMapper);
        inject(guard, "materialMapper", orderMaterialMapper);
        inject(guard, "reportMapper", reportMapper);
        when(orderMapper.selectCount(any())).thenReturn(0L);
        when(orderMaterialMapper.selectCount(any())).thenReturn(1L);
        assertEquals("生产工单用料发料仓引用", guard.blockingReason(30L));

        when(orderMaterialMapper.selectCount(any())).thenReturn(0L);
        when(reportMapper.selectCount(any())).thenReturn(1L);
        assertEquals("生产报工工位引用", guard.blockingReason(30L));

        when(reportMapper.selectCount(any())).thenReturn(0L);
        assertNull(guard.blockingReason(30L));
    }
}
