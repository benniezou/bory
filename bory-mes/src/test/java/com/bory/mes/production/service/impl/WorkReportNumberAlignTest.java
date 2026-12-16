package com.bory.mes.production.service.impl;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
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
import org.mockito.InOrder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 报工取号序列自愈（BORY-12-0119 / Q048）：
 * sys_number_sequence 落后 production_work_report 存量最大单号（迁移/导入无编码日志）时，
 * 直接 generate 会发出已占用的 RPT 单号并撞唯一键（Duplicate entry 500）。
 * reportWork 必须在取号前按表内最大流水抬升序列下界（ensureMinimum），且只升不降、无存量不动。
 */
class WorkReportNumberAlignTest
{
    private ProductionOrderMapper moMapper;

    private ProductionWorkReportMapper reportMapper;

    private BusinessNumberService businessNumberService;

    private ProductionOrderServiceImpl service;

    @BeforeEach
    void setUp()
    {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                ProductionWorkReport.class);
        moMapper = mock(ProductionOrderMapper.class);
        reportMapper = mock(ProductionWorkReportMapper.class);
        businessNumberService = mock(BusinessNumberService.class);
        service = new ProductionOrderServiceImpl();
        inject(service, "moMapper", moMapper);
        inject(service, "reportMapper", reportMapper);
        inject(service, "businessNumberService", businessNumberService);
        inject(service, "stateLogWriter", mock(ProductionOrderStateLogWriter.class));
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

    private ProductionOrder openMo()
    {
        ProductionOrder mo = new ProductionOrder();
        mo.setId(1L);
        mo.setMoNo("MO-202612-00001");
        mo.setPlanQty(new BigDecimal("100"));
        mo.setCompletedQty(BigDecimal.ZERO);
        mo.setMoStatus("IN_PROGRESS");
        return mo;
    }

    private ProductionWorkReport report()
    {
        ProductionWorkReport report = new ProductionWorkReport();
        report.setMoId(1L);
        report.setQualifiedQty(new BigDecimal("1"));
        report.setScrapQty(BigDecimal.ZERO);
        return report;
    }

    @Test
    void raisesSequenceToExistingMaxBeforeGenerate()
    {
        when(moMapper.selectByIdForUpdate(1L)).thenReturn(openMo());
        when(reportMapper.selectList(any())).thenReturn(List.of());
        // 序列当前只到 6，表内存量已至 RPT-202612-00019（迁移/导入产生，无编码日志）
        when(businessNumberService.preview(eq("WORK_REPORT"), any())).thenReturn("RPT-202612-00007");
        when(reportMapper.selectMaxReportSerial("RPT-202612-")).thenReturn(19L);
        when(businessNumberService.generate(anyString(), any(), anyLong())).thenReturn("RPT-202612-00020");

        ProductionWorkReport saved = service.reportWork(report(), "tester");

        assertEquals("RPT-202612-00020", saved.getReportNo());
        // 必须先抬升下界再取号，否则 generate 会发出已占用单号
        InOrder ordered = inOrder(businessNumberService);
        ordered.verify(businessNumberService).preview(eq("WORK_REPORT"), any());
        ordered.verify(businessNumberService).ensureMinimum(eq("WORK_REPORT"), any(), eq(19L));
        ordered.verify(businessNumberService).generate(eq("WORK_REPORT"), any(), anyLong());
    }

    @Test
    void skipsEnsureMinimumWhenNoExistingReport()
    {
        when(moMapper.selectByIdForUpdate(1L)).thenReturn(openMo());
        when(reportMapper.selectList(any())).thenReturn(List.of());
        when(businessNumberService.preview(eq("WORK_REPORT"), any())).thenReturn("RPT-202612-00007");
        when(reportMapper.selectMaxReportSerial("RPT-202612-")).thenReturn(null);
        when(businessNumberService.generate(anyString(), any(), anyLong())).thenReturn("RPT-202612-00007");

        service.reportWork(report(), "tester");

        verify(businessNumberService, never()).ensureMinimum(anyString(), any(), anyLong());
        verify(businessNumberService).generate(eq("WORK_REPORT"), any(), anyLong());
    }

    @Test
    void toleratesMissingPreviewAndStillGenerates()
    {
        // 防御性回归：preview 异常场景（mock 默认返回 null / 空串）不得阻断取号
        when(moMapper.selectByIdForUpdate(1L)).thenReturn(openMo());
        when(reportMapper.selectList(any())).thenReturn(List.of());
        when(businessNumberService.generate(anyString(), any(), anyLong())).thenReturn("RPT-202612-00007");

        service.reportWork(report(), "tester");

        verify(reportMapper).insert(any(ProductionWorkReport.class));
        verify(businessNumberService, never()).ensureMinimum(anyString(), any(), anyLong());
    }
}
