package com.bory.mes.production.service.impl;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.mes.production.domain.ProductionOrder;
import com.bory.mes.production.domain.ProductionWorkReport;
import com.bory.mes.production.mapper.ProductionOrderMapper;
import com.bory.mes.production.mapper.ProductionWorkReportMapper;
import com.bory.mes.production.service.ProductionOrderStateLogWriter;
import com.bory.mes.production.service.impl.ProductionOrderServiceImpl;
import com.bory.system.number.service.BusinessNumberService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 超计划报工守卫（BORY-12-0177）：同工单同工序累计（合格+报废）不得超过工单计划数量，
 * 工单级计划量是唯一可靠来源，无损耗容差。
 */
class ProductionWorkReportGuardTest
{
    private ProductionOrderMapper moMapper;

    private ProductionWorkReportMapper reportMapper;

    private BusinessNumberService businessNumberService;

    private ProductionOrderStateLogWriter stateLogWriter;

    private ProductionOrderServiceImpl service;

    @BeforeEach
    void setUp()
    {
        // 守卫内的 LambdaQueryWrapper 依赖已注册的表元数据
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                ProductionWorkReport.class);
        moMapper = mock(ProductionOrderMapper.class);
        reportMapper = mock(ProductionWorkReportMapper.class);
        businessNumberService = mock(BusinessNumberService.class);
        stateLogWriter = mock(ProductionOrderStateLogWriter.class);
        service = new ProductionOrderServiceImpl();
        inject(service, "moMapper", moMapper);
        inject(service, "reportMapper", reportMapper);
        inject(service, "businessNumberService", businessNumberService);
        inject(service, "stateLogWriter", stateLogWriter);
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

    private static ProductionOrder mo(String planQty, String status)
    {
        ProductionOrder mo = new ProductionOrder();
        mo.setId(1L);
        mo.setMoNo("MO-202612-00001");
        mo.setPlanQty(new BigDecimal(planQty));
        mo.setCompletedQty(BigDecimal.ZERO);
        mo.setMoStatus(status);
        return mo;
    }

    private static ProductionWorkReport report(String qualified, String scrap)
    {
        ProductionWorkReport report = new ProductionWorkReport();
        report.setMoId(1L);
        report.setQualifiedQty(new BigDecimal(qualified));
        report.setScrapQty(new BigDecimal(scrap));
        return report;
    }

    @Test
    void rejectsOverPlanReport()
    {
        when(moMapper.selectByIdForUpdate(1L)).thenReturn(mo("10", "IN_PROGRESS"));
        when(reportMapper.selectList(any())).thenReturn(List.of(report("10", "0")));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.reportWork(report("1", "0"), "tester"));
        assertTrue(ex.getMessage().contains("超计划"), ex.getMessage());
        assertTrue(ex.getMessage().contains("11"), ex.getMessage());
        assertTrue(ex.getMessage().contains("10"), ex.getMessage());
        verify(reportMapper, never()).insert(any(ProductionWorkReport.class));
    }

    @Test
    void scrapCountsTowardsPlan()
    {
        when(moMapper.selectByIdForUpdate(1L)).thenReturn(mo("10", "IN_PROGRESS"));
        when(reportMapper.selectList(any())).thenReturn(List.of(report("7", "3")));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.reportWork(report("0", "1"), "tester"));
        assertTrue(ex.getMessage().contains("超计划"), ex.getMessage());
        verify(reportMapper, never()).insert(any(ProductionWorkReport.class));
    }

    @Test
    void allowsReportUpToPlan()
    {
        when(moMapper.selectByIdForUpdate(1L)).thenReturn(mo("10", "IN_PROGRESS"));
        when(reportMapper.selectList(any())).thenReturn(List.of(report("4", "1")));
        when(businessNumberService.generate(anyString(), any(), anyLong())).thenReturn("RPT-202612-00001");

        ProductionWorkReport saved = service.reportWork(report("5", "0"), "tester");
        assertEquals("RPT-202612-00001", saved.getReportNo());
        assertEquals(10, saved.getOperationSeq());
        verify(reportMapper).insert(saved);
    }
}
