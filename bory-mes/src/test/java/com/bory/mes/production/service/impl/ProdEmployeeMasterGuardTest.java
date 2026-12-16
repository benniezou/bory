package com.bory.mes.production.service.impl;

import java.lang.reflect.Field;
import java.time.LocalDate;
import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.core.domain.entity.SysUser;
import com.bory.common.exception.ServiceException;
import com.bory.mes.production.domain.ProdEmployee;
import com.bory.mes.production.domain.ProdEmployeeSkill;
import com.bory.mes.production.mapper.ProdEmployeeMapper;
import com.bory.mes.production.mapper.ProdEmployeeSkillMapper;
import com.bory.mes.production.mapper.ProdTeamMemberMapper;
import com.bory.mes.production.service.impl.ProdEmployeeServiceImpl;
import com.bory.system.mapper.SysUserMapper;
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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 生产人员档案守卫（Q090 / BORY-12-0169）：建档复用 sys_user（用户存在、一人一档、
 * 姓名快照），编码 PROD_EMPLOYEE 发号前跑存量序列对齐，编辑不触碰编码/user_id，
 * 删除受报工引用与班组在组双重守卫并连带技能/资质明细；技能明细校验类型与有效期区间。
 */
class ProdEmployeeMasterGuardTest
{
    private ProdEmployeeMapper employeeMapper;

    private ProdEmployeeSkillMapper skillMapper;

    private ProdTeamMemberMapper teamMemberMapper;

    private SysUserMapper sysUserMapper;

    private BusinessNumberService businessNumberService;

    private ISysDeleteLogService deleteLogService;

    private ProdEmployeeServiceImpl service;

    @BeforeEach
    void setUp()
    {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                ProdEmployee.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                ProdEmployeeSkill.class);
        employeeMapper = mock(ProdEmployeeMapper.class);
        skillMapper = mock(ProdEmployeeSkillMapper.class);
        teamMemberMapper = mock(ProdTeamMemberMapper.class);
        sysUserMapper = mock(SysUserMapper.class);
        businessNumberService = mock(BusinessNumberService.class);
        deleteLogService = mock(ISysDeleteLogService.class);
        service = new ProdEmployeeServiceImpl();
        inject(service, "employeeMapper", employeeMapper);
        inject(service, "skillMapper", skillMapper);
        inject(service, "teamMemberMapper", teamMemberMapper);
        inject(service, "sysUserMapper", sysUserMapper);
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

    private static SysUser user(Long id, String status)
    {
        SysUser u = new SysUser();
        u.setUserId(id);
        u.setUserName("zhangsan" + id);
        u.setCnName("张三" + id);
        u.setStatus(status);
        return u;
    }

    private static ProdEmployee emp(Long id, Long userId, String code, String status)
    {
        ProdEmployee e = new ProdEmployee();
        e.setId(id);
        e.setUserId(userId);
        e.setEmpCode(code);
        e.setEmpName("张三" + id);
        e.setJobType("贴片工");
        e.setStatus(status);
        return e;
    }

    private static ProdEmployee newEmp()
    {
        ProdEmployee e = new ProdEmployee();
        e.setUserId(9L);
        e.setJobType("焊接工");
        return e;
    }

    // ---------- 建档 ----------

    @Test
    void createRejectsUnknownUser()
    {
        when(sysUserMapper.selectById(9L)).thenReturn(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.createEmployee(newEmp(), "tester"));
        assertTrue(ex.getMessage().contains("不存在"), ex.getMessage());
    }

    @Test
    void createRejectsDuplicateProfile()
    {
        when(sysUserMapper.selectById(9L)).thenReturn(user(9L, "0"));
        when(employeeMapper.selectByUserId(9L)).thenReturn(emp(1L, 9L, "PE-202612-00001", "ENABLED"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.createEmployee(newEmp(), "tester"));
        assertTrue(ex.getMessage().contains("重复建档"), ex.getMessage());
    }

    @Test
    void createAlignsSequenceAndSnapshotsName()
    {
        when(sysUserMapper.selectById(9L)).thenReturn(user(9L, "0"));
        when(businessNumberService.preview(eq("PROD_EMPLOYEE"), any())).thenReturn("PE-202612-00001");
        when(employeeMapper.selectMaxEmpSerial("PE-202612-")).thenReturn(88L);
        when(businessNumberService.generate(eq("PROD_EMPLOYEE"), any(), anyLong()))
                .thenReturn("PE-202612-00089");

        ProdEmployee saved = service.createEmployee(newEmp(), "tester");

        verify(businessNumberService).ensureMinimum(eq("PROD_EMPLOYEE"), any(), eq(88L));
        assertEquals("PE-202612-00089", saved.getEmpCode());
        assertEquals("ENABLED", saved.getStatus());
        assertEquals("0", saved.getDelFlag());
        assertEquals("张三9", saved.getEmpName());
        assertEquals("zhangsan9", saved.getUserName());
        verify(employeeMapper).insert(saved);
    }

    @Test
    void createRejectsClientSuppliedCode()
    {
        when(sysUserMapper.selectById(9L)).thenReturn(user(9L, "0"));
        ProdEmployee e = newEmp();
        e.setEmpCode("PE-MYSELF");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.createEmployee(e, "tester"));
        assertTrue(ex.getMessage().contains("发号"), ex.getMessage());
    }

    // ---------- 编辑 ----------

    @Test
    void updateRejectsBadStatus()
    {
        when(employeeMapper.selectById(1L)).thenReturn(emp(1L, 9L, "PE-202612-00001", "ENABLED"));
        ProdEmployee patch = emp(1L, 9L, "ignored", "ACTIVE");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.updateEmployee(patch, "tester"));
        assertTrue(ex.getMessage().contains("ENABLED"), ex.getMessage());
        verify(employeeMapper, never()).updateById(any(ProdEmployee.class));
    }

    @Test
    void updateNeverTouchesCodeOrUserId()
    {
        when(employeeMapper.selectById(1L)).thenReturn(emp(1L, 9L, "PE-202612-00001", "ENABLED"));
        when(employeeMapper.updateById(any(ProdEmployee.class))).thenReturn(1);

        // 入参带编码/换 user_id 也不生效：update 对象由服务端重建
        service.updateEmployee(emp(1L, 77L, "PE-HACKED", "DISABLED"), "tester");

        ArgumentCaptor<ProdEmployee> captor = ArgumentCaptor.forClass(ProdEmployee.class);
        verify(employeeMapper).updateById(captor.capture());
        assertNull(captor.getValue().getEmpCode());
        assertNull(captor.getValue().getUserId());
        assertEquals("DISABLED", captor.getValue().getStatus());
    }

    // ---------- 删除守卫 ----------

    @Test
    void deleteRejectsReportReferencedEmployee()
    {
        when(employeeMapper.selectBatchIds(List.of(1L))).thenReturn(List.of(emp(1L, 9L, "PE-202612-00001", "DISABLED")));
        when(employeeMapper.selectReportReferencedUserIds(List.of(9L))).thenReturn(List.of(9L));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.deleteEmployeeByIds(new Long[] {1L}));
        assertTrue(ex.getMessage().contains("报工"), ex.getMessage());
        verify(employeeMapper, never()).deleteById(anyLong());
    }

    @Test
    void deleteRejectsActiveTeamMember()
    {
        when(employeeMapper.selectBatchIds(List.of(1L))).thenReturn(List.of(emp(1L, 9L, "PE-202612-00001", "DISABLED")));
        when(employeeMapper.selectReportReferencedUserIds(anyList())).thenReturn(List.of());
        when(teamMemberMapper.selectActiveTeamRefEmployeeIds(List.of(1L))).thenReturn(List.of(1L));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.deleteEmployeeByIds(new Long[] {1L}));
        assertTrue(ex.getMessage().contains("离组"), ex.getMessage());
        verify(employeeMapper, never()).deleteById(anyLong());
    }

    @Test
    void deleteUnreferencedRecordsDeleteLogAndCascadesSkills()
    {
        when(employeeMapper.selectBatchIds(List.of(2L))).thenReturn(List.of(emp(2L, 9L, "PE-202612-00002", "DISABLED")));
        when(employeeMapper.selectReportReferencedUserIds(anyList())).thenReturn(List.of());
        when(teamMemberMapper.selectActiveTeamRefEmployeeIds(anyList())).thenReturn(List.of());
        when(employeeMapper.deleteById(2L)).thenReturn(1);

        assertEquals(1, service.deleteEmployeeByIds(new Long[] {2L, null}));
        verify(deleteLogService).record(eq("MES"), eq("PROD_EMPLOYEE"), eq(2L), eq("PE-202612-00002"),
                any(), eq(null), eq(null));
        verify(skillMapper).delete(any(LambdaQueryWrapper.class));
    }

    // ---------- 技能/资质明细 ----------

    private static ProdEmployeeSkill skill(String type, LocalDate from, LocalDate until)
    {
        ProdEmployeeSkill s = new ProdEmployeeSkill();
        s.setEmployeeId(1L);
        s.setSkillType(type);
        s.setSkillName("SMT贴片");
        s.setValidFrom(from);
        s.setValidUntil(until);
        return s;
    }

    @Test
    void createSkillRejectsUnknownEmployeeOrBadType()
    {
        when(employeeMapper.selectById(1L)).thenReturn(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.createSkill(skill("SKILL", null, null), "tester"));
        assertTrue(ex.getMessage().contains("不存在"), ex.getMessage());

        when(employeeMapper.selectById(1L)).thenReturn(emp(1L, 9L, "PE-202612-00001", "ENABLED"));
        ServiceException typeEx = assertThrows(ServiceException.class,
                () -> service.createSkill(skill("CERT", null, null), "tester"));
        assertTrue(typeEx.getMessage().contains("SKILL"), typeEx.getMessage());
    }

    @Test
    void createSkillRejectsValidRangeInverted()
    {
        when(employeeMapper.selectById(1L)).thenReturn(emp(1L, 9L, "PE-202612-00001", "ENABLED"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.createSkill(skill("QUALIFICATION",
                        LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 1)), "tester"));
        assertTrue(ex.getMessage().contains("有效期"), ex.getMessage());
    }

    @Test
    void createQualificationDefaultsEnabledAndKeepsLongTerm()
    {
        when(employeeMapper.selectById(1L)).thenReturn(emp(1L, 9L, "PE-202612-00001", "ENABLED"));
        when(skillMapper.insert(any(ProdEmployeeSkill.class))).thenReturn(1);

        ProdEmployeeSkill saved = service.createSkill(
                skill("QUALIFICATION", LocalDate.of(2026, 1, 1), null), "tester");

        assertEquals("ENABLED", saved.getStatus());
        assertEquals("0", saved.getDelFlag());
        assertNull(saved.getValidUntil());
        verify(skillMapper).insert(saved);
    }
}
