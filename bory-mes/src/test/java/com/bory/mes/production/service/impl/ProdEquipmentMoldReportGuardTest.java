package com.bory.mes.production.service.impl;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.eam.equipment.domain.EamEquipment;
import com.bory.eam.equipment.service.IEamEquipmentService;
import com.bory.eam.mold.domain.Mold;
import com.bory.eam.mold.domain.MoldUsage;
import com.bory.eam.mold.domain.dto.StartUsageDTO;
import com.bory.eam.mold.service.IMoldService;
import com.bory.eam.mold.service.IMoldUsageService;
import com.bory.mes.production.domain.ProductionOrder;
import com.bory.mes.production.domain.ProductionWorkReport;
import com.bory.mes.production.mapper.ProdEmployeeMapper;
import com.bory.mes.production.mapper.ProductionOrderMapper;
import com.bory.mes.production.mapper.ProductionWorkReportMapper;
import com.bory.mes.production.mapper.WorkCenterMapper;
import com.bory.mes.production.service.ProductionOrderStateLogWriter;
import com.bory.mes.production.service.impl.ProductionOrderServiceImpl;
import com.bory.system.mapper.UserMapper;
import com.bory.system.number.service.BusinessNumberService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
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
 * 报工设备/模具接线守卫（Q091 / BORY-12-0170）：传 equipment_code 即校验存在于
 * md_equipment 且状态可用（REPAIRING/MAINTENANCE/SCRAPPED 拒报），名称按主档落快照；
 * 传 mold_id 即校验模具启用未报废，并接续该模具进行中的 mold_usage（USING）——
 * 同工单直接挂用、AVAILABLE 走 AMS 唯一上模入口自动登记、异工单占用拒报；
 * 两列均可空，未传不触碰台账/模具表，历史口径不动。
 */
class ProdEquipmentMoldReportGuardTest
{
    private IEamEquipmentService eamEquipmentService;

    private IMoldService moldService;

    private IMoldUsageService moldUsageService;

    private ProductionOrderServiceImpl service;

    @BeforeEach
    void setUp()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, ProductionWorkReport.class);
        TableInfoHelper.initTableInfo(assistant, EamEquipment.class);
        TableInfoHelper.initTableInfo(assistant, Mold.class);
        TableInfoHelper.initTableInfo(assistant, MoldUsage.class);
        eamEquipmentService = mock(IEamEquipmentService.class);
        moldService = mock(IMoldService.class);
        moldUsageService = mock(IMoldUsageService.class);
        ProductionOrderMapper moMapper = mock(ProductionOrderMapper.class);
        ProductionWorkReportMapper reportMapper = mock(ProductionWorkReportMapper.class);
        BusinessNumberService numberService = mock(BusinessNumberService.class);
        ProductionOrderStateLogWriter stateLogWriter = mock(ProductionOrderStateLogWriter.class);
        service = new ProductionOrderServiceImpl();
        inject(service, "moMapper", moMapper);
        inject(service, "reportMapper", reportMapper);
        inject(service, "businessNumberService", numberService);
        inject(service, "stateLogWriter", stateLogWriter);
        inject(service, "workCenterMapper", mock(WorkCenterMapper.class));
        inject(service, "sysUserMapper", mock(UserMapper.class));
        inject(service, "prodEmployeeMapper", mock(ProdEmployeeMapper.class));
        inject(service, "eamEquipmentService", eamEquipmentService);
        inject(service, "moldService", moldService);
        inject(service, "moldUsageService", moldUsageService);

        ProductionOrder mo = new ProductionOrder();
        mo.setId(1L);
        mo.setMoNo("MO-202612-00001");
        mo.setPlanQty(new BigDecimal("10"));
        mo.setCompletedQty(BigDecimal.ZERO);
        mo.setMoStatus("IN_PROGRESS");
        mo.setProductId(8001L);
        mo.setBomId(9001L);
        when(moMapper.selectByIdForUpdate(1L)).thenReturn(mo);
        when(reportMapper.selectList(any())).thenReturn(List.of());
        when(numberService.generate(anyString(), any(), anyLong())).thenReturn("RPT-202612-00001");
        when(reportMapper.insert(any(ProductionWorkReport.class))).thenReturn(1);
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

    private static ProductionWorkReport baseReport()
    {
        ProductionWorkReport report = new ProductionWorkReport();
        report.setMoId(1L);
        report.setQualifiedQty(new BigDecimal("2"));
        report.setScrapQty(BigDecimal.ZERO);
        return report;
    }

    private static EamEquipment equipment(String code, String name, String status)
    {
        EamEquipment e = new EamEquipment();
        e.setId(7001L);
        e.setEquipCode(code);
        e.setAssetName(name);
        e.setStatus(status);
        return e;
    }

    private static Mold mold(Long id, String code, String name, String status, Integer enabled)
    {
        Mold m = new Mold();
        m.setId(id);
        m.setMoldCode(code);
        m.setMoldName(name);
        m.setStatus(status);
        m.setEnabled(enabled);
        return m;
    }

    private static MoldUsage using(Long usageId, Long moldId, Long moId)
    {
        MoldUsage u = new MoldUsage();
        u.setId(usageId);
        u.setMoldId(moldId);
        u.setProductionOrderId(moId);
        u.setStatus("USING");
        return u;
    }

    // ---------- 设备台账接线 ----------

    @Test
    void reportSnapshotsEquipmentNameFromLedger()
    {
        when(eamEquipmentService.selectEamEquipmentByCode(any())).thenReturn(equipment("EQ-001", "贴片机A", "RUNNING"));

        ProductionWorkReport saved = service.reportWork(reportWithEquipment(" EQ-001 "), "tester");

        assertEquals("EQ-001", saved.getEquipmentCode());
        assertEquals("贴片机A", saved.getEquipmentName());
    }

    @Test
    void reportRejectsEquipmentMissingFromLedger()
    {
        when(eamEquipmentService.selectEamEquipmentByCode(any())).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.reportWork(reportWithEquipment("EQ-NONE"), "tester"));
        assertTrue(ex.getMessage().contains("不存在"), ex.getMessage());
    }

    @Test
    void reportRejectsEquipmentInBlockedStatus()
    {
        when(eamEquipmentService.selectEamEquipmentByCode(any())).thenReturn(equipment("EQ-001", "贴片机A", "REPAIRING"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.reportWork(reportWithEquipment("EQ-001"), "tester"));
        assertTrue(ex.getMessage().contains("不能报工"), ex.getMessage());
    }

    @Test
    void reportWithoutEquipmentKeepsLegacyFreeTextNull()
    {
        ProductionWorkReport saved = service.reportWork(baseReport(), "tester");

        assertNull(saved.getEquipmentCode());
        assertNull(saved.getEquipmentName());
        verify(eamEquipmentService, never()).selectEamEquipmentByCode(any());
    }

    private static ProductionWorkReport reportWithEquipment(String code)
    {
        ProductionWorkReport report = baseReport();
        report.setEquipmentCode(code);
        return report;
    }

    // ---------- 模具使用记录接线 ----------

    @Test
    void reportLinksOpenUsageOfSameOrderWithoutStart()
    {
        when(moldService.selectMoldById(500L)).thenReturn(mold(500L, "MD-001", "注塑模1", "IN_USE", 1));
        when(moldUsageService.selectOpenUsageByMold(500L)).thenReturn(using(600L, 500L, 1L));

        ProductionWorkReport saved = service.reportWork(reportWithMold(500L), "tester");

        assertEquals(600L, saved.getMoldUsageId());
        assertEquals("MD-001", saved.getMoldCode());
        assertEquals("注塑模1", saved.getMoldName());
        verify(moldUsageService, never()).startUsage(any(), anyString());
    }

    @Test
    void reportRejectsMoldOccupiedByOtherOrder()
    {
        when(moldService.selectMoldById(500L)).thenReturn(mold(500L, "MD-001", "注塑模1", "IN_USE", 1));
        when(moldUsageService.selectOpenUsageByMold(500L)).thenReturn(using(600L, 500L, 2L));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.reportWork(reportWithMold(500L), "tester"));
        assertTrue(ex.getMessage().contains("已被其他工单上模占用"), ex.getMessage());
    }

    @Test
    void reportAutoStartsUsageForAvailableMold()
    {
        when(moldService.selectMoldById(500L)).thenReturn(mold(500L, "MD-001", "注塑模1", "AVAILABLE", 1));
        when(moldUsageService.selectOpenUsageByMold(500L)).thenReturn(null);
        when(moldUsageService.startUsage(any(StartUsageDTO.class), anyString())).thenReturn(700L);

        ProductionWorkReport saved = service.reportWork(reportWithMold(500L), "tester");

        assertEquals(700L, saved.getMoldUsageId());
        ArgumentCaptor<StartUsageDTO> captor = ArgumentCaptor.forClass(StartUsageDTO.class);
        verify(moldUsageService).startUsage(captor.capture(), anyString());
        StartUsageDTO dto = captor.getValue();
        assertEquals(500L, dto.getMoldId());
        assertEquals("PRODUCTION", dto.getUsageType());
        assertEquals(1L, dto.getProductionOrderId());
        assertEquals(8001L, dto.getMaterialId());
        assertEquals(9001L, dto.getBomId());
    }

    @Test
    void reportRejectsMoldWithoutOpenUsageAndNotAvailable()
    {
        when(moldService.selectMoldById(500L)).thenReturn(mold(500L, "MD-001", "注塑模1", "REPAIRING", 1));
        when(moldUsageService.selectOpenUsageByMold(500L)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.reportWork(reportWithMold(500L), "tester"));
        assertTrue(ex.getMessage().contains("无进行中上模记录"), ex.getMessage());
    }

    @Test
    void reportRejectsDisabledOrUnknownMold()
    {
        when(moldService.selectMoldById(500L)).thenReturn(mold(500L, "MD-001", "注塑模1", "AVAILABLE", 0));
        ServiceException disabled = assertThrows(ServiceException.class,
                () -> service.reportWork(reportWithMold(500L), "tester"));
        assertTrue(disabled.getMessage().contains("已停用"), disabled.getMessage());

        when(moldService.selectMoldById(501L)).thenReturn(null);
        ServiceException missing = assertThrows(ServiceException.class,
                () -> service.reportWork(reportWithMold(501L), "tester"));
        assertTrue(missing.getMessage().contains("不存在"), missing.getMessage());
    }

    @Test
    void reportWithoutMoldDoesNotTouchMoldStack()
    {
        ProductionWorkReport saved = service.reportWork(baseReport(), "tester");

        assertNull(saved.getMoldId());
        assertNull(saved.getMoldUsageId());
        verify(moldService, never()).selectMoldById(any());
        verify(moldUsageService, never()).selectOpenUsageByMold(any());
    }

    private static ProductionWorkReport reportWithMold(Long moldId)
    {
        ProductionWorkReport report = baseReport();
        report.setMoldId(moldId);
        return report;
    }

    // ---------- 组合：设备 + 模具（上模携带设备快照） ----------

    @Test
    void reportPassesEquipmentSnapshotIntoAutoStartUsage()
    {
        when(eamEquipmentService.selectEamEquipmentByCode(any())).thenReturn(equipment("EQ-001", "贴片机A", "STANDBY"));
        when(moldService.selectMoldById(500L)).thenReturn(mold(500L, "MD-001", "注塑模1", "AVAILABLE", 1));
        when(moldUsageService.selectOpenUsageByMold(500L)).thenReturn(null);
        when(moldUsageService.startUsage(any(StartUsageDTO.class), anyString())).thenReturn(700L);

        ProductionWorkReport report = reportWithMold(500L);
        report.setEquipmentCode("EQ-001");
        ProductionWorkReport saved = service.reportWork(report, "tester");

        assertEquals("贴片机A", saved.getEquipmentName());
        ArgumentCaptor<StartUsageDTO> captor = ArgumentCaptor.forClass(StartUsageDTO.class);
        verify(moldUsageService).startUsage(captor.capture(), anyString());
        assertEquals("EQ-001", captor.getValue().getEquipmentCode());
        assertEquals("贴片机A", captor.getValue().getEquipmentName());
    }
}
