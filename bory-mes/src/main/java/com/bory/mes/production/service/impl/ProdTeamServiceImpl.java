package com.bory.mes.production.service.impl;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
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
import com.bory.mes.production.service.IProdTeamService;
import com.bory.gad.site.domain.Site;
import com.bory.gad.site.mapper.SiteMapper;
import com.bory.system.mapper.SysUserMapper;
import com.bory.system.number.service.BusinessNumberService;
import com.bory.system.service.ISysDeleteLogService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 班组主档与成员历史 Service 实现（Q090 / BORY-12-0169）
 * <p>
 * 主档口径对齐 Q089 工作中心：编码 PROD_TEAM 发号（主键服务端预生成、取号前跑
 * 存量流水对齐守卫）、状态 ENABLED/DISABLED、删除为逻辑删除。车间/工作中心为可选
 * 引用，填了必须存在且启用；负责人按 sys_user 落姓名快照。
 * 成员履历一行一段（join_time/leave_time），入组要求班组启用 + 人员档案启用 +
 * 同人同组不重复在组，离组只写 leave_time 不删行；有在组成员的班组拒删。
 * </p>
 *
 * @author bory
 * @date 2026-12-13
 */
@Service
public class ProdTeamServiceImpl implements IProdTeamService
{
    /** 统一编码中心业务类型（sys_number_rule.rule_code='PROD_TEAM'） */
    private static final String BUSINESS_TYPE_TEAM = "PROD_TEAM";

    private static final String SITE_ENABLED = "ENABLED";

    private static final String DEL_EXIST = "0";

    @Autowired
    private ProdTeamMapper teamMapper;

    @Autowired
    private ProdTeamMemberMapper memberMapper;

    @Autowired
    private ProdEmployeeMapper employeeMapper;

    @Autowired
    private WorkCenterMapper workCenterMapper;

    @Autowired
    private SiteMapper siteMapper;

    @Autowired
    private SysUserMapper sysUserMapper;

    @Autowired
    private BusinessNumberService businessNumberService;

    @Autowired
    private ISysDeleteLogService deleteLogService;

    @Override
    public IPage<ProdTeam> selectTeamPage(Page<ProdTeam> page, ProdTeam query)
    {
        ProdTeam q = query == null ? new ProdTeam() : query;
        LambdaQueryWrapper<ProdTeam> wrapper = new LambdaQueryWrapper<ProdTeam>()
                .like(hasText(q.getTeamCode()), ProdTeam::getTeamCode, q.getTeamCode())
                .like(hasText(q.getTeamName()), ProdTeam::getTeamName, q.getTeamName())
                .eq(q.getWorkshopSiteId() != null, ProdTeam::getWorkshopSiteId, q.getWorkshopSiteId())
                .eq(q.getWorkCenterId() != null, ProdTeam::getWorkCenterId, q.getWorkCenterId())
                .eq(hasText(q.getStatus()), ProdTeam::getStatus, q.getStatus())
                .orderByDesc(ProdTeam::getId);
        IPage<ProdTeam> result = teamMapper.selectPage(page, wrapper);
        fillDisplayFields(result.getRecords());
        return result;
    }

    @Override
    public ProdTeam selectTeamById(Long id)
    {
        if (id == null)
        {
            throw new ServiceException("班组ID不能为空");
        }
        ProdTeam team = teamMapper.selectById(id);
        if (team != null)
        {
            fillDisplayFields(List.of(team));
        }
        return team;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProdTeam createTeam(ProdTeam team, String operator)
    {
        if (team == null || !hasText(team.getTeamName()))
        {
            throw new ServiceException("班组名称不能为空");
        }
        assertReferences(team);
        String status = hasText(team.getStatus()) ? team.getStatus() : STATUS_ENABLED;
        assertStatus(status);
        if (hasText(team.getTeamCode()))
        {
            throw new ServiceException("班组编码由编码中心统一发号，请勿传入");
        }

        // 主键由服务端预生成（忽略前端入参）：编码日志可用 business_id 反查班组
        team.setId(IdWorker.getId());
        team.setDelFlag(DEL_EXIST);
        team.setStatus(status);
        team.setLeaderName(resolveLeaderName(team.getLeaderUserId()));
        Map<String, Object> numberContext = new HashMap<>(2);
        alignSequenceWithExisting(numberContext);
        team.setTeamCode(businessNumberService.generate(BUSINESS_TYPE_TEAM, numberContext, team.getId()));
        team.setCreateBy(operator);
        team.setUpdateBy(operator);
        teamMapper.insert(team);
        return team;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateTeam(ProdTeam team, String operator)
    {
        if (team == null || team.getId() == null)
        {
            throw new ServiceException("班组ID不能为空");
        }
        ProdTeam existing = teamMapper.selectById(team.getId());
        if (existing == null)
        {
            throw new ServiceException("班组不存在或已删除");
        }
        if (!hasText(team.getTeamName()))
        {
            throw new ServiceException("班组名称不能为空");
        }
        assertReferences(team);
        String status = hasText(team.getStatus()) ? team.getStatus() : existing.getStatus();
        assertStatus(status);

        ProdTeam update = new ProdTeam();
        update.setId(existing.getId());
        // 编码不随编辑入参变化
        update.setTeamName(team.getTeamName());
        update.setWorkshopSiteId(team.getWorkshopSiteId());
        update.setWorkCenterId(team.getWorkCenterId());
        update.setLeaderUserId(team.getLeaderUserId());
        update.setLeaderName(resolveLeaderName(team.getLeaderUserId()));
        update.setStatus(status);
        update.setRemark(team.getRemark());
        update.setUpdateBy(operator);
        teamMapper.updateById(update);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteTeamByIds(Long[] ids)
    {
        if (ids == null || ids.length == 0)
        {
            throw new ServiceException("请选择要删除的班组");
        }
        Set<Long> idSet = new LinkedHashSet<>();
        for (Long id : ids)
        {
            if (id != null)
            {
                idSet.add(id);
            }
        }
        if (idSet.isEmpty())
        {
            throw new ServiceException("请选择要删除的班组");
        }
        List<Long> teamIds = new ArrayList<>(idSet);
        for (Long teamId : teamIds)
        {
            List<Long> active = memberMapper.selectActiveEmployeeIds(teamId);
            if (active != null && !active.isEmpty())
            {
                ProdTeam team = teamMapper.selectById(teamId);
                throw new ServiceException("班组【" + (team == null ? teamId : team.getTeamName())
                        + "】存在在组成员，不允许删除，请先办理离组或改为停用");
            }
        }
        int count = 0;
        for (Long teamId : teamIds)
        {
            ProdTeam team = teamMapper.selectById(teamId);
            if (team == null)
            {
                continue;
            }
            Map<String, Object> snapshot = new LinkedHashMap<>();
            snapshot.put("id", team.getId());
            snapshot.put("teamCode", team.getTeamCode());
            snapshot.put("teamName", team.getTeamName());
            snapshot.put("workshopSiteId", team.getWorkshopSiteId());
            snapshot.put("workCenterId", team.getWorkCenterId());
            snapshot.put("status", team.getStatus());
            deleteLogService.record("MES", "PROD_TEAM", team.getId(), team.getTeamCode(), snapshot, null, null);
            count += teamMapper.deleteById(teamId);
        }
        return count;
    }

    @Override
    public List<ProdTeamMember> selectMembers(Long teamId, boolean activeOnly)
    {
        if (teamId == null)
        {
            throw new ServiceException("班组ID不能为空");
        }
        return memberMapper.selectList(new LambdaQueryWrapper<ProdTeamMember>()
                .eq(ProdTeamMember::getTeamId, teamId)
                .isNull(activeOnly, ProdTeamMember::getLeaveTime)
                .orderByDesc(ProdTeamMember::getJoinTime));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProdTeamMember addMember(ProdTeamMember member, String operator)
    {
        if (member == null || member.getTeamId() == null || member.getEmployeeId() == null)
        {
            throw new ServiceException("班组与生产人员不能为空");
        }
        ProdTeam team = teamMapper.selectById(member.getTeamId());
        if (team == null)
        {
            throw new ServiceException("班组不存在或已删除");
        }
        if (!STATUS_ENABLED.equals(team.getStatus()))
        {
            throw new ServiceException("班组【" + team.getTeamName() + "】已停用，不能新增成员");
        }
        ProdEmployee employee = employeeMapper.selectById(member.getEmployeeId());
        if (employee == null)
        {
            throw new ServiceException("生产人员档案不存在或已删除，请先建档");
        }
        if (!STATUS_ENABLED.equals(employee.getStatus()))
        {
            throw new ServiceException("人员【" + employee.getEmpName() + "】档案已停用，不能入组");
        }
        if (memberMapper.selectActiveMember(member.getTeamId(), member.getEmployeeId()) != null)
        {
            throw new ServiceException("人员【" + employee.getEmpName() + "】已在班组中，不能重复入组");
        }

        member.setId(IdWorker.getId());
        member.setDelFlag(DEL_EXIST);
        // 姓名/工种按档案落快照，档案改名不回刷历史
        member.setEmpName(employee.getEmpName());
        member.setJobType(employee.getJobType());
        member.setJoinTime(member.getJoinTime() == null ? LocalDateTime.now() : member.getJoinTime());
        member.setLeaveTime(null);
        member.setCreateBy(operator);
        member.setUpdateBy(operator);
        memberMapper.insert(member);
        return member;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void leaveMember(Long memberId, String operator)
    {
        if (memberId == null)
        {
            throw new ServiceException("成员记录ID不能为空");
        }
        ProdTeamMember member = memberMapper.selectById(memberId);
        if (member == null)
        {
            throw new ServiceException("成员记录不存在或已删除");
        }
        if (member.getLeaveTime() != null)
        {
            throw new ServiceException("该成员已离组，无需重复操作");
        }
        ProdTeamMember update = new ProdTeamMember();
        update.setId(member.getId());
        update.setLeaveTime(LocalDateTime.now());
        update.setUpdateBy(operator);
        memberMapper.updateById(update);
    }

    /** 引用校验：车间/工作中心填了必须存在且启用（停用车间/中心不允许挂新班组） */
    private void assertReferences(ProdTeam team)
    {
        if (team.getWorkshopSiteId() != null)
        {
            Site site = siteMapper.selectById(team.getWorkshopSiteId());
            if (site == null)
            {
                throw new ServiceException("所属车间不存在或已删除");
            }
            if (!SITE_ENABLED.equals(site.getStatus()))
            {
                throw new ServiceException("所属车间【" + site.getSiteName() + "】已停用");
            }
        }
        if (team.getWorkCenterId() != null)
        {
            WorkCenter wc = workCenterMapper.selectById(team.getWorkCenterId());
            if (wc == null)
            {
                throw new ServiceException("挂靠工作中心不存在或已删除");
            }
            if (!SITE_ENABLED.equals(wc.getStatus()))
            {
                throw new ServiceException("挂靠工作中心【" + wc.getWcName() + "】已停用");
            }
        }
        if (team.getLeaderUserId() != null && sysUserMapper.selectById(team.getLeaderUserId()) == null)
        {
            throw new ServiceException("班组长对应的系统用户不存在或已删除");
        }
    }

    /** 负责人姓名快照：按 sys_user 中文名称，缺省回退登录账号；未填负责人返回 null */
    private String resolveLeaderName(Long leaderUserId)
    {
        if (leaderUserId == null)
        {
            return null;
        }
        SysUser user = sysUserMapper.selectById(leaderUserId);
        if (user == null)
        {
            throw new ServiceException("班组长对应的系统用户不存在或已删除");
        }
        return hasText(user.getCnName()) ? user.getCnName() : user.getUserName();
    }

    private void assertStatus(String status)
    {
        if (!STATUS_ENABLED.equals(status) && !STATUS_DISABLED.equals(status))
        {
            throw new ServiceException("状态只能为 ENABLED（启用）或 DISABLED（停用）");
        }
    }

    /**
     * 通用取号守卫（BORY-12-0119 同口径）：存量班组编码可能来自迁移/手工导入，
     * 序列落后表内最大流水时先抬升下界再发号，避免撞 uk_team_code。
     */
    private void alignSequenceWithExisting(Map<String, Object> numberContext)
    {
        String preview = businessNumberService.preview(BUSINESS_TYPE_TEAM, numberContext);
        if (!hasText(preview))
        {
            return;
        }
        int serialSeparator = preview.lastIndexOf('-');
        if (serialSeparator < 0 || serialSeparator == preview.length() - 1)
        {
            return;
        }
        Long maxSerial = teamMapper.selectMaxTeamSerial(preview.substring(0, serialSeparator + 1));
        if (maxSerial != null && maxSerial > 0)
        {
            businessNumberService.ensureMinimum(BUSINESS_TYPE_TEAM, numberContext, maxSerial);
        }
    }

    /** 车间/工作中心名称与在组人数回填（主档不存引用名快照列，改名即时生效） */
    private void fillDisplayFields(List<ProdTeam> rows)
    {
        if (rows == null || rows.isEmpty())
        {
            return;
        }
        List<Long> siteIds = rows.stream().map(ProdTeam::getWorkshopSiteId)
                .filter(java.util.Objects::nonNull).distinct().toList();
        Map<Long, String> siteNames = siteIds.isEmpty() ? Map.of()
                : siteMapper.selectBatchIds(siteIds).stream()
                        .collect(Collectors.toMap(Site::getId, Site::getSiteName, (a, b) -> a));
        List<Long> wcIds = rows.stream().map(ProdTeam::getWorkCenterId)
                .filter(java.util.Objects::nonNull).distinct().toList();
        Map<Long, String> wcNames = wcIds.isEmpty() ? Map.of()
                : workCenterMapper.selectBatchIds(wcIds).stream()
                        .collect(Collectors.toMap(WorkCenter::getId, WorkCenter::getWcName, (a, b) -> a));
        List<Long> teamIds = rows.stream().map(ProdTeam::getId).filter(java.util.Objects::nonNull).toList();
        Map<Long, Long> activeCounts = teamIds.isEmpty() ? Map.of()
                : memberMapper.selectList(new LambdaQueryWrapper<ProdTeamMember>()
                        .select(ProdTeamMember::getTeamId)
                        .in(ProdTeamMember::getTeamId, teamIds)
                        .isNull(ProdTeamMember::getLeaveTime)).stream()
                        .collect(Collectors.groupingBy(ProdTeamMember::getTeamId, Collectors.counting()));
        for (ProdTeam team : rows)
        {
            team.setWorkshopSiteName(siteNames.get(team.getWorkshopSiteId()));
            team.setWorkCenterName(wcNames.get(team.getWorkCenterId()));
            team.setActiveMemberCount(activeCounts.getOrDefault(team.getId(), 0L).intValue());
        }
    }

    private static boolean hasText(String value)
    {
        return value != null && !value.isBlank();
    }
}
