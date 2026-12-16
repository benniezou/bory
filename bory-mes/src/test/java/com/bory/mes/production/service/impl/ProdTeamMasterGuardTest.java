package com.bory.mes.production.service.impl;

import java.lang.reflect.Field;
import java.time.LocalDateTime;
import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.core.domain.entity.SysUser;
import com.bory.common.exception.ServiceException;
import com.bory.mes.production.domain.ProdEmployee;
import com.bory.mes.production.domain.ProdTeam;
import com.bory.mes.production.domain.ProdTeamMember;
import com.bory.mes.production.domain.WorkCenter;
import com.bory.mes.production.mapper.ProdEmployeeMapper;
import com.bory.mes.production.mapper.ProdTeamMapper;
import com.bory.mes.production.mapper.ProdTeamMemberMapper;
import com.bory.mes.production.mapper.WorkCenterMapper;
import com.bory.gad.site.domain.Site;
import com.bory.gad.site.mapper.SiteMapper;
import com.bory.mes.production.service.impl.ProdTeamServiceImpl;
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
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 班组主档与成员历史守卫（Q090 / BORY-12-0169）：编码 PROD_TEAM 发号前序列对齐、
 * 车间/工作中心/负责人引用校验（停用即拒）、编辑不触碰编码、有在组成员拒删；
 * 入组要求班组启用 + 档案启用 + 不重复在组并落姓名/工种快照，离组写 leave_time 且不删行。
 */
class ProdTeamMasterGuardTest
{
    private ProdTeamMapper teamMapper;

    private ProdTeamMemberMapper memberMapper;

    private ProdEmployeeMapper employeeMapper;

    private WorkCenterMapper workCenterMapper;

    private SiteMapper siteMapper;

    private SysUserMapper sysUserMapper;

    private BusinessNumberService businessNumberService;

    private ISysDeleteLogService deleteLogService;

    private ProdTeamServiceImpl service;

    @BeforeEach
    void setUp()
    {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                ProdTeam.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                ProdTeamMember.class);
        teamMapper = mock(ProdTeamMapper.class);
        memberMapper = mock(ProdTeamMemberMapper.class);
        employeeMapper = mock(ProdEmployeeMapper.class);
        workCenterMapper = mock(WorkCenterMapper.class);
        siteMapper = mock(SiteMapper.class);
        sysUserMapper = mock(SysUserMapper.class);
        businessNumberService = mock(BusinessNumberService.class);
        deleteLogService = mock(ISysDeleteLogService.class);
        service = new ProdTeamServiceImpl();
        inject(service, "teamMapper", teamMapper);
        inject(service, "memberMapper", memberMapper);
        inject(service, "employeeMapper", employeeMapper);
        inject(service, "workCenterMapper", workCenterMapper);
        inject(service, "siteMapper", siteMapper);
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

    private static ProdTeam team(Long id, String code, String status)
    {
        ProdTeam t = new ProdTeam();
        t.setId(id);
        t.setTeamCode(code);
        t.setTeamName("装配一组");
        t.setStatus(status);
        return t;
    }

    private static ProdTeam newTeam()
    {
        ProdTeam t = new ProdTeam();
        t.setTeamName("装配一组");
        return t;
    }

    private static ProdEmployee emp(Long id, String status)
    {
        ProdEmployee e = new ProdEmployee();
        e.setId(id);
        e.setUserId(100L + id);
        e.setEmpCode("PE-202612-0000" + id);
        e.setEmpName("张三" + id);
        e.setJobType("贴片工");
        e.setStatus(status);
        return e;
    }

    // ---------- 建组 ----------

    @Test
    void createAlignsSequenceBeforeGenerate()
    {
        when(businessNumberService.preview(eq("PROD_TEAM"), any())).thenReturn("PT-202612-00001");
        when(teamMapper.selectMaxTeamSerial("PT-202612-")).thenReturn(66L);
        when(businessNumberService.generate(eq("PROD_TEAM"), any(), anyLong())).thenReturn("PT-202612-00067");

        ProdTeam saved = service.createTeam(newTeam(), "tester");

        verify(businessNumberService).ensureMinimum(eq("PROD_TEAM"), any(), eq(66L));
        assertEquals("PT-202612-00067", saved.getTeamCode());
        assertEquals("ENABLED", saved.getStatus());
        assertEquals("0", saved.getDelFlag());
        verify(teamMapper).insert(saved);
    }

    @Test
    void createRejectsClientSuppliedCode()
    {
        ProdTeam t = newTeam();
        t.setTeamCode("PT-MYSELF");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.createTeam(t, "tester"));
        assertTrue(ex.getMessage().contains("发号"), ex.getMessage());
    }

    @Test
    void createRejectsDisabledWorkCenterAndUnknownLeader()
    {
        ProdTeam withWc = newTeam();
        withWc.setWorkCenterId(7L);
        WorkCenter wc = new WorkCenter();
        wc.setId(7L);
        wc.setWcName("SMT中心");
        wc.setStatus("DISABLED");
        when(workCenterMapper.selectById(7L)).thenReturn(wc);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.createTeam(withWc, "tester"));
        assertTrue(ex.getMessage().contains("已停用"), ex.getMessage());

        ProdTeam withLeader = newTeam();
        withLeader.setLeaderUserId(55L);
        when(sysUserMapper.selectById(55L)).thenReturn(null);
        ServiceException leaderEx = assertThrows(ServiceException.class,
                () -> service.createTeam(withLeader, "tester"));
        assertTrue(leaderEx.getMessage().contains("班组长"), leaderEx.getMessage());
    }

    @Test
    void createSnapshotsLeaderNameFromSysUser()
    {
        Site site = new Site();
        site.setId(100L);
        site.setSiteName("一号车间");
        site.setStatus("ENABLED");
        SysUser leader = new SysUser();
        leader.setUserId(55L);
        leader.setUserName("ligang");
        leader.setCnName("李刚");
        leader.setStatus("0");
        when(siteMapper.selectById(100L)).thenReturn(site);
        when(sysUserMapper.selectById(55L)).thenReturn(leader);
        when(businessNumberService.generate(eq("PROD_TEAM"), any(), anyLong())).thenReturn("PT-202612-00001");

        ProdTeam t = newTeam();
        t.setWorkshopSiteId(100L);
        t.setLeaderUserId(55L);
        ProdTeam saved = service.createTeam(t, "tester");
        assertEquals("李刚", saved.getLeaderName());
    }

    // ---------- 编辑 ----------

    @Test
    void updateNeverTouchesCode()
    {
        when(teamMapper.selectById(1L)).thenReturn(team(1L, "PT-202612-00001", "ENABLED"));
        when(teamMapper.updateById(any(ProdTeam.class))).thenReturn(1);

        service.updateTeam(team(1L, "PT-HACKED", "DISABLED"), "tester");

        ArgumentCaptor<ProdTeam> captor = ArgumentCaptor.forClass(ProdTeam.class);
        verify(teamMapper).updateById(captor.capture());
        assertNull(captor.getValue().getTeamCode());
        assertEquals("DISABLED", captor.getValue().getStatus());
    }

    // ---------- 删除守卫 ----------

    @Test
    void deleteRejectsWithActiveMembers()
    {
        when(memberMapper.selectActiveEmployeeIds(1L)).thenReturn(List.of(10L));
        when(teamMapper.selectById(1L)).thenReturn(team(1L, "PT-202612-00001", "ENABLED"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.deleteTeamByIds(new Long[] {1L}));
        assertTrue(ex.getMessage().contains("在组成员"), ex.getMessage());
        verify(teamMapper, never()).deleteById(anyLong());
    }

    @Test
    void deleteWithoutMembersRecordsDeleteLog()
    {
        when(memberMapper.selectActiveEmployeeIds(2L)).thenReturn(List.of());
        when(teamMapper.selectById(2L)).thenReturn(team(2L, "PT-202612-00002", "DISABLED"));
        when(teamMapper.deleteById(2L)).thenReturn(1);

        assertEquals(1, service.deleteTeamByIds(new Long[] {2L, null}));
        verify(deleteLogService).record(eq("MES"), eq("PROD_TEAM"), eq(2L), eq("PT-202612-00002"),
                any(), eq(null), eq(null));
    }

    // ---------- 成员履历 ----------

    private static ProdTeamMember member(Long teamId, Long employeeId)
    {
        ProdTeamMember m = new ProdTeamMember();
        m.setTeamId(teamId);
        m.setEmployeeId(employeeId);
        return m;
    }

    @Test
    void addMemberRejectsDisabledTeam()
    {
        when(teamMapper.selectById(1L)).thenReturn(team(1L, "PT-202612-00001", "DISABLED"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.addMember(member(1L, 10L), "tester"));
        assertTrue(ex.getMessage().contains("已停用"), ex.getMessage());
    }

    @Test
    void addMemberRequiresActiveEmployeeProfile()
    {
        when(teamMapper.selectById(1L)).thenReturn(team(1L, "PT-202612-00001", "ENABLED"));
        when(employeeMapper.selectById(10L)).thenReturn(null);
        ServiceException missing = assertThrows(ServiceException.class,
                () -> service.addMember(member(1L, 10L), "tester"));
        assertTrue(missing.getMessage().contains("建档"), missing.getMessage());

        when(employeeMapper.selectById(10L)).thenReturn(emp(10L, "DISABLED"));
        ServiceException disabled = assertThrows(ServiceException.class,
                () -> service.addMember(member(1L, 10L), "tester"));
        assertTrue(disabled.getMessage().contains("已停用"), disabled.getMessage());
    }

    @Test
    void addMemberRejectsDuplicateActive()
    {
        when(teamMapper.selectById(1L)).thenReturn(team(1L, "PT-202612-00001", "ENABLED"));
        when(employeeMapper.selectById(10L)).thenReturn(emp(10L, "ENABLED"));
        when(memberMapper.selectActiveMember(1L, 10L)).thenReturn(member(1L, 10L));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.addMember(member(1L, 10L), "tester"));
        assertTrue(ex.getMessage().contains("重复入组"), ex.getMessage());
    }

    @Test
    void addMemberSnapshotsNameAndJobType()
    {
        when(teamMapper.selectById(1L)).thenReturn(team(1L, "PT-202612-00001", "ENABLED"));
        when(employeeMapper.selectById(10L)).thenReturn(emp(10L, "ENABLED"));
        when(memberMapper.insert(any(ProdTeamMember.class))).thenReturn(1);

        ProdTeamMember saved = service.addMember(member(1L, 10L), "tester");

        assertEquals("张三10", saved.getEmpName());
        assertEquals("贴片工", saved.getJobType());
        assertEquals("0", saved.getDelFlag());
        assertNull(saved.getLeaveTime());
        assertTrue(saved.getJoinTime().isBefore(LocalDateTime.now().plusMinutes(1)));
    }

    @Test
    void leaveMemberSetsLeaveTimeAndRejectsTwice()
    {
        ProdTeamMember active = member(1L, 10L);
        active.setId(99L);
        active.setJoinTime(LocalDateTime.of(2026, 12, 1, 9, 0));
        when(memberMapper.selectById(99L)).thenReturn(active);
        when(memberMapper.updateById(any(ProdTeamMember.class))).thenReturn(1);

        service.leaveMember(99L, "tester");

        ArgumentCaptor<ProdTeamMember> captor = ArgumentCaptor.forClass(ProdTeamMember.class);
        verify(memberMapper).updateById(captor.capture());
        assertNull(captor.getValue().getJoinTime());
        assertTrue(captor.getValue().getLeaveTime() != null);

        ProdTeamMember left = member(1L, 10L);
        left.setId(99L);
        left.setLeaveTime(LocalDateTime.now());
        when(memberMapper.selectById(98L)).thenReturn(left);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.leaveMember(98L, "tester"));
        assertTrue(ex.getMessage().contains("已离组"), ex.getMessage());
    }
}
