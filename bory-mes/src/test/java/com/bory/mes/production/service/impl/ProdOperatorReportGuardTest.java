package com.bory.mes.production.service.impl;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.core.domain.entity.SysUser;
import com.bory.common.exception.ServiceException;
import com.bory.mes.production.domain.ProdEmployee;
import com.bory.mes.production.domain.ProductionOrder;
import com.bory.mes.production.domain.ProductionWorkReport;
import com.bory.mes.production.mapper.ProdEmployeeMapper;
import com.bory.mes.production.mapper.ProductionOrderMapper;
import com.bory.mes.production.mapper.ProductionWorkReportMapper;
import com.bory.mes.production.mapper.WorkCenterMapper;
import com.bory.mes.production.service.ProductionOrderStateLogWriter;
import com.bory.mes.production.service.impl.ProductionOrderServiceImpl;
import com.bory.system.mapper.SysUserMapper;
import com.bory.system.number.service.BusinessNumberService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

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
 * 报工人员落 operator_id 接线守卫（Q090 / BORY-12-0169）：传 operatorId 时校验
 * sys_user 存在且未停用、生产人员档案存在则必须启用，operator_name 由服务端按用户
 * 中文名称覆盖落快照（前端传名不作数）；未传 operatorId 沿用自由文本旧口径不动用户表。
 */
class ProdOperatorReportGuardTest
{
    private SysUserMapper sysUserMapper;

    private ProdEmployeeMapper prodEmployeeMapper;

    private ProductionOrderServiceImpl service;

    @BeforeEach
    void setUp()
    {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                ProductionWorkReport.class);
        sysUserMapper = mock(SysUserMapper.class);
        prodEmployeeMapper = mock(ProdEmployeeMapper.class);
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
        inject(service, "sysUserMapper", sysUserMapper);
        inject(service, "prodEmployeeMapper", prodEmployeeMapper);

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

    private static SysUser user(Long id, String status)
    {
        SysUser u = new SysUser();
        u.setUserId(id);
        u.setUserName("wangwu");
        u.setCnName("王五");
        u.setStatus(status);
        return u;
    }

    private static ProdEmployee empProfile(Long userId, String status)
    {
        ProdEmployee e = new ProdEmployee();
        e.setId(10L);
        e.setUserId(userId);
        e.setEmpCode("PE-202612-00010");
        e.setEmpName("王五");
        e.setStatus(status);
        return e;
    }

    private static ProductionWorkReport reportWithOperator(Long operatorId, String freeTextName)
    {
        ProductionWorkReport report = new ProductionWorkReport();
        report.setMoId(1L);
        report.setQualifiedQty(new BigDecimal("2"));
        report.setScrapQty(BigDecimal.ZERO);
        report.setOperatorId(operatorId);
        report.setOperatorName(freeTextName);
        return report;
    }

    @Test
    void reportSnapshotsOperatorNameFromSysUser()
    {
        when(sysUserMapper.selectById(9L)).thenReturn(user(9L, "0"));
        when(prodEmployeeMapper.selectByUserId(9L)).thenReturn(empProfile(9L, "ENABLED"));

        // 前端即使夹带自由文本姓名，服务端也按 sys_user 中文名称覆盖快照
        ProductionWorkReport saved = service.reportWork(reportWithOperator(9L, "随便写的名字"), "tester");

        assertEquals(9L, saved.getOperatorId());
        assertEquals("王五", saved.getOperatorName());
    }

    @Test
    void reportFallsBackToUserNameWhenCnNameMissing()
    {
        SysUser noCn = user(9L, "0");
        noCn.setCnName(null);
        when(sysUserMapper.selectById(9L)).thenReturn(noCn);

        ProductionWorkReport saved = service.reportWork(reportWithOperator(9L, null), "tester");
        assertEquals("wangwu", saved.getOperatorName());
    }

    @Test
    void reportRejectsUnknownOperatorUser()
    {
        when(sysUserMapper.selectById(9L)).thenReturn(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.reportWork(reportWithOperator(9L, null), "tester"));
        assertTrue(ex.getMessage().contains("不存在"), ex.getMessage());
    }

    @Test
    void reportRejectsDisabledUser()
    {
        when(sysUserMapper.selectById(9L)).thenReturn(user(9L, "1"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.reportWork(reportWithOperator(9L, null), "tester"));
        assertTrue(ex.getMessage().contains("已停用"), ex.getMessage());
    }

    @Test
    void reportRejectsDisabledEmployeeProfile()
    {
        when(sysUserMapper.selectById(9L)).thenReturn(user(9L, "0"));
        when(prodEmployeeMapper.selectByUserId(9L)).thenReturn(empProfile(9L, "DISABLED"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.reportWork(reportWithOperator(9L, null), "tester"));
        assertTrue(ex.getMessage().contains("档案已停用"), ex.getMessage());
    }

    @Test
    void reportWithoutOperatorIdKeepsLegacyFreeText()
    {
        // 未建档人员仍可报工（历史自由文本口径），且不触碰用户表
        ProductionWorkReport saved = service.reportWork(reportWithOperator(null, "临时工老赵"), "tester");

        assertNull(saved.getOperatorId());
        assertEquals("临时工老赵", saved.getOperatorName());
        verify(sysUserMapper, never()).selectById(anyLong());
    }

    @Test
    void reportWithoutOperatorIdOrNameDefaultsToLoginUser()
    {
        ProductionWorkReport saved = service.reportWork(reportWithOperator(null, null), "tester");
        assertEquals("tester", saved.getOperatorName());
        assertNull(saved.getOperatorId());
    }
}
