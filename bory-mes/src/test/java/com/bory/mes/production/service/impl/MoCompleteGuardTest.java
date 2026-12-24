package com.bory.mes.production.service.impl;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.inventory.service.IStockReceiptService;
import com.bory.mes.production.domain.ProductionOrder;
import com.bory.mes.production.domain.ProductionWorkReport;
import com.bory.mes.production.domain.dto.MoCompleteRequest;
import com.bory.mes.production.mapper.ProductionOrderMapper;
import com.bory.mes.production.mapper.ProductionWorkReportMapper;
import com.bory.mes.production.service.impl.ProductionOrderServiceImpl;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 完工入库守卫（BORY-12-0180）：已完工工单重复提交由状态校验拒绝，
 * 容差内重复提交由「累计完工不得超过计划数量」封顶。
 * <p>
 * BORY-12-0082 增补：工单存在报工记录时，累计完工不得超过累计合格报工
 * （完工只认合格量，报工报废不抬升完工上限；无报工记录维持直接完工放行）。
 * </p>
 */
class MoCompleteGuardTest
{
    private ProductionOrderMapper moMapper;

    private ProductionWorkReportMapper reportMapper;

    private IStockReceiptService receiptService;

    private ProductionOrderServiceImpl service;

    @BeforeEach
    void setUp()
    {
        // 守卫内的 LambdaQueryWrapper 依赖已注册的表元数据
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                ProductionWorkReport.class);
        moMapper = mock(ProductionOrderMapper.class);
        reportMapper = mock(ProductionWorkReportMapper.class);
        receiptService = mock(IStockReceiptService.class);
        service = new ProductionOrderServiceImpl();
        inject(service, "moMapper", moMapper);
        inject(service, "reportMapper", reportMapper);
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

    private static ProductionWorkReport report(String qualified, String scrap)
    {
        ProductionWorkReport r = new ProductionWorkReport();
        r.setMoId(1L);
        r.setQualifiedQty(new BigDecimal(qualified));
        r.setScrapQty(new BigDecimal(scrap));
        return r;
    }

    @Test
    void rejectsCompleteOverCumulativeQualifiedReports()
    {
        when(moMapper.selectByIdForUpdate(1L)).thenReturn(mo("10", "4", "PARTIAL_COMPLETED"));
        // 有效报工累计合格 3；已完工 4 已达上限，本次 2 只会更超
        when(reportMapper.selectList(any())).thenReturn(List.of(report("2", "1"), report("1", "0")));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.completeMo(request("2"), "tester"));
        assertTrue(ex.getMessage().contains("累计合格报工"), ex.getMessage());
        assertTrue(ex.getMessage().contains("6"), ex.getMessage());
        assertTrue(ex.getMessage().contains("3"), ex.getMessage());
        verifyNoInteractions(receiptService);
    }

    @Test
    void reportScrapDoesNotLiftCompleteCap()
    {
        when(moMapper.selectByIdForUpdate(1L)).thenReturn(mo("10", "0", "IN_PROGRESS"));
        // 合格 4 + 报废 3：完工上限只认合格量 4，报废不得折算成完工额度
        when(reportMapper.selectList(any())).thenReturn(List.of(report("4", "3")));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.completeMo(request("5"), "tester"));
        assertTrue(ex.getMessage().contains("累计合格报工"), ex.getMessage());
        verifyNoInteractions(receiptService);
    }

    @Test
    void allowsCompleteUpToCumulativeQualifiedReports()
    {
        when(moMapper.selectByIdForUpdate(1L)).thenReturn(mo("10", "0", "IN_PROGRESS"));
        when(reportMapper.selectList(any())).thenReturn(List.of(report("8", "2")));

        // 累计完工 8 = 累计合格报工 8，报工守卫放行；后续因缺省入库库位被拦截，
        // 用以证明失败点已越过「完工≤合格报工」校验
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.completeMo(request("8"), "tester"));
        assertTrue(ex.getMessage().contains("仓库、库区、库位"), ex.getMessage());
    }

    @Test
    void allowsDirectCompleteWhenNoReportsExist()
    {
        when(moMapper.selectByIdForUpdate(1L)).thenReturn(mo("10", "0", "IN_PROGRESS"));
        when(reportMapper.selectList(any())).thenReturn(List.of());

        // 无报工记录维持既有「免报工直接完工」口径：守卫放行至库位校验
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.completeMo(request("10"), "tester"));
        assertTrue(ex.getMessage().contains("仓库、库区、库位"), ex.getMessage());
    }
}
