package com.bory.mes.production.service.impl;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.mes.production.domain.ProductionOrder;
import com.bory.mes.production.domain.ProductionWorkReport;
import com.bory.mes.production.domain.WorkCenter;
import com.bory.mes.production.mapper.ProductionOrderMapper;
import com.bory.mes.production.mapper.ProductionWorkReportMapper;
import com.bory.mes.production.mapper.WorkCenterMapper;
import com.bory.mes.production.service.ProductionOrderStateLogWriter;
import com.bory.gad.site.domain.Site;
import com.bory.gad.site.mapper.SiteMapper;
import com.bory.mes.production.service.impl.ProductionOrderServiceImpl;
import com.bory.mes.production.service.impl.WorkCenterServiceImpl;
import com.bory.system.number.service.BusinessNumberService;
import com.bory.system.service.ISysDeleteLogService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 工作中心主档守卫（Q089 / BORY-12-0168）：编码统一发号前的存量序列对齐、
 * 车间存在且启用校验、删除引用守卫、PMC 产能读取口径（启用中心标准产能合计），
 * 以及工序报工对工作中心主档的引用校验（停用/不存在拒报，启用落名称快照）。
 */
class WorkCenterMasterGuardTest
{
    private WorkCenterMapper workCenterMapper;

    private SiteMapper siteMapper;

    private BusinessNumberService businessNumberService;

    private ISysDeleteLogService deleteLogService;

    private WorkCenterServiceImpl service;

    @BeforeEach
    void setUp()
    {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                WorkCenter.class);
        workCenterMapper = mock(WorkCenterMapper.class);
        siteMapper = mock(SiteMapper.class);
        businessNumberService = mock(BusinessNumberService.class);
        deleteLogService = mock(ISysDeleteLogService.class);
        service = new WorkCenterServiceImpl();
        inject(service, "workCenterMapper", workCenterMapper);
        inject(service, "siteMapper", siteMapper);
        inject(service, "businessNumberService", businessNumberService);
        inject(service, "deleteLogService", deleteLogService);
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

    private static Site site(String status)
    {
        Site site = new Site();
        site.setId(100L);
        site.setSiteName("一号车间");
        site.setStatus(status);
        return site;
    }

    private static WorkCenter center(Long id, String code, String status, String capacity)
    {
        WorkCenter wc = new WorkCenter();
        wc.setId(id);
        wc.setWcCode(code);
        wc.setWcName("中心" + id);
        wc.setWorkshopSiteId(100L);
        wc.setStatus(status);
        wc.setStdDailyCapacity(capacity == null ? null : new BigDecimal(capacity));
        return wc;
    }

    private static WorkCenter newWc()
    {
        WorkCenter wc = new WorkCenter();
        wc.setWcName("SMT贴片机中心");
        wc.setWorkshopSiteId(100L);
        wc.setStdDailyCapacity(new BigDecimal("1200"));
        return wc;
    }

    // ---------- 新建发号 ----------

    @Test
    void createRejectsMissingSite()
    {
        when(siteMapper.selectById(100L)).thenReturn(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.createWorkCenter(newWc(), "tester"));
        assertTrue(ex.getMessage().contains("不存在"), ex.getMessage());
    }

    @Test
    void createRejectsDisabledSite()
    {
        when(siteMapper.selectById(100L)).thenReturn(site("DISABLED"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.createWorkCenter(newWc(), "tester"));
        assertTrue(ex.getMessage().contains("已停用"), ex.getMessage());
    }

    @Test
    void createAlignsSequenceBeforeGenerate()
    {
        when(siteMapper.selectById(100L)).thenReturn(site("ENABLED"));
        when(businessNumberService.preview(eq("WORK_CENTER"), any())).thenReturn("WC-202612-00001");
        when(workCenterMapper.selectMaxWcSerial("WC-202612-")).thenReturn(999L);
        when(businessNumberService.generate(eq("WORK_CENTER"), any(), anyLong())).thenReturn("WC-202612-01000");

        WorkCenter saved = service.createWorkCenter(newWc(), "tester");

        verify(businessNumberService).ensureMinimum(eq("WORK_CENTER"), any(), eq(999L));
        assertEquals("WC-202612-01000", saved.getWcCode());
        assertEquals("ENABLED", saved.getStatus());
        assertEquals("0", saved.getDelFlag());
        verify(workCenterMapper).insert(saved);
    }

    @Test
    void createRejectsClientSuppliedCode()
    {
        when(siteMapper.selectById(100L)).thenReturn(site("ENABLED"));
        WorkCenter wc = newWc();
        wc.setWcCode("WC-MYSELF");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.createWorkCenter(wc, "tester"));
        assertTrue(ex.getMessage().contains("发号"), ex.getMessage());
    }

    // ---------- 编辑 ----------

    @Test
    void updateRejectsUnknownOrBadStatus()
    {
        when(workCenterMapper.selectById(1L)).thenReturn(center(1L, "WC-202612-00001", "ENABLED", "10"));
        when(siteMapper.selectById(100L)).thenReturn(site("ENABLED"));

        WorkCenter patch = center(1L, "ignored", "ACTIVE", "10");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.updateWorkCenter(patch, "tester"));
        assertTrue(ex.getMessage().contains("ENABLED"), ex.getMessage());
        verify(workCenterMapper, never()).updateById(any(WorkCenter.class));
    }

    @Test
    void updateNeverTouchesCode()
    {
        when(workCenterMapper.selectById(1L)).thenReturn(center(1L, "WC-202612-00001", "ENABLED", "10"));
        when(siteMapper.selectById(100L)).thenReturn(site("ENABLED"));
        when(workCenterMapper.updateById(any(WorkCenter.class))).thenReturn(1);

        // 入参带编码也不生效：update 对象由服务端重建，编码列不参与编辑
        service.updateWorkCenter(center(1L, "WC-HACKED", "DISABLED", "12"), "tester");

        ArgumentCaptor<WorkCenter> captor = ArgumentCaptor.forClass(WorkCenter.class);
        verify(workCenterMapper).updateById(captor.capture());
        assertNull(captor.getValue().getWcCode());
        assertEquals("DISABLED", captor.getValue().getStatus());
    }

    // ---------- 删除守卫 ----------

    @Test
    void deleteRejectsReferencedCenter()
    {
        when(workCenterMapper.selectReferencedWcIds(List.of(1L))).thenReturn(List.of(1L));
        when(workCenterMapper.selectBatchIds(List.of(1L)))
                .thenReturn(List.of(center(1L, "WC-202612-00001", "ENABLED", "10")));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.deleteWorkCenterByIds(new Long[] {1L}));
        assertTrue(ex.getMessage().contains("报工"), ex.getMessage());
        verify(workCenterMapper, never()).deleteById(anyLong());
    }

    @Test
    void deleteUnreferencedRecordsDeleteLog()
    {
        when(workCenterMapper.selectReferencedWcIds(anyList())).thenReturn(List.of());
        when(workCenterMapper.selectById(2L)).thenReturn(center(2L, "WC-202612-00002", "DISABLED", "8"));
        when(workCenterMapper.deleteById(2L)).thenReturn(1);

        assertEquals(1, service.deleteWorkCenterByIds(new Long[] {2L, null}));
        verify(deleteLogService).record(eq("MES"), eq("WORK_CENTER"), eq(2L), eq("WC-202612-00002"),
                any(), eq(null), eq(null));
    }

    // ---------- PMC 产能读取 ----------

    @Test
    void stdCapacitySumsEnabledCentersOnly()
    {
        when(workCenterMapper.selectEnabledBySiteIds(List.of(100L))).thenReturn(List.of(
                center(1L, "WC-1", "ENABLED", "500"),
                center(2L, "WC-2", "ENABLED", null),
                center(3L, "WC-3", "ENABLED", "0")));

        assertEquals(new BigDecimal("500"), service.selectEnabledStdCapacity(100L));
        assertNull(service.selectEnabledStdCapacity(null));
    }

    @Test
    void stdCapacityNullWhenNoPositive()
    {
        when(workCenterMapper.selectEnabledBySiteIds(anyList()))
                .thenReturn(List.of(center(1L, "WC-1", "ENABLED", "0")));
        assertNull(service.selectEnabledStdCapacity(100L));
    }

    // ---------- 工序报工引用（Q089 接线） ----------

    private ProductionOrderServiceImpl moServiceWith(WorkCenterMapper wcMapper)
    {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                ProductionWorkReport.class);
        ProductionOrderMapper moMapper = mock(ProductionOrderMapper.class);
        ProductionWorkReportMapper reportMapper = mock(ProductionWorkReportMapper.class);
        BusinessNumberService numberService = mock(BusinessNumberService.class);
        ProductionOrderStateLogWriter stateLogWriter = mock(ProductionOrderStateLogWriter.class);
        ProductionOrderServiceImpl impl = new ProductionOrderServiceImpl();
        inject(impl, "moMapper", moMapper);
        inject(impl, "reportMapper", reportMapper);
        inject(impl, "businessNumberService", numberService);
        inject(impl, "stateLogWriter", stateLogWriter);
        inject(impl, "workCenterMapper", wcMapper);

        ProductionOrder mo = new ProductionOrder();
        mo.setId(1L);
        mo.setMoNo("MO-202612-00001");
        mo.setPlanQty(new BigDecimal("10"));
        mo.setCompletedQty(BigDecimal.ZERO);
        mo.setMoStatus("IN_PROGRESS");
        when(moMapper.selectByIdForUpdate(1L)).thenReturn(mo);
        when(reportMapper.selectList(any())).thenReturn(List.of());
        when(numberService.generate(anyString(), any(), anyLong())).thenReturn("RPT-202612-00001");
        when(reportMapper.insert(any(ProductionWorkReport.class))).thenReturn(1);
        return impl;
    }

    private static ProductionWorkReport reportWithCenter(Long wcId)
    {
        ProductionWorkReport report = new ProductionWorkReport();
        report.setMoId(1L);
        report.setQualifiedQty(new BigDecimal("2"));
        report.setScrapQty(BigDecimal.ZERO);
        report.setWorkCenterId(wcId);
        return report;
    }

    @Test
    void reportSnapshotsEnabledWorkCenterName()
    {
        WorkCenterMapper wcMapper = mock(WorkCenterMapper.class);
        when(wcMapper.selectById(7L)).thenReturn(center(7L, "WC-202612-00007", "ENABLED", "300"));
        ProductionOrderServiceImpl impl = moServiceWith(wcMapper);

        ProductionWorkReport saved = impl.reportWork(reportWithCenter(7L), "tester");
        assertEquals("中心7", saved.getWorkCenterName());
    }

    @Test
    void reportRejectsDisabledWorkCenter()
    {
        WorkCenterMapper wcMapper = mock(WorkCenterMapper.class);
        when(wcMapper.selectById(7L)).thenReturn(center(7L, "WC-202612-00007", "DISABLED", "300"));
        ProductionOrderServiceImpl impl = moServiceWith(wcMapper);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> impl.reportWork(reportWithCenter(7L), "tester"));
        assertTrue(ex.getMessage().contains("已停用"), ex.getMessage());
    }

    @Test
    void reportRejectsMissingWorkCenter()
    {
        WorkCenterMapper wcMapper = mock(WorkCenterMapper.class);
        when(wcMapper.selectById(7L)).thenReturn(null);
        ProductionOrderServiceImpl impl = moServiceWith(wcMapper);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> impl.reportWork(reportWithCenter(7L), "tester"));
        assertTrue(ex.getMessage().contains("不存在"), ex.getMessage());
    }
}
