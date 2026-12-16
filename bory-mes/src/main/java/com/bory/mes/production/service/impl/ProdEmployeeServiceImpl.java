package com.bory.mes.production.service.impl;

import java.time.LocalDate;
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
import com.bory.mes.production.domain.ProdEmployeeSkill;
import com.bory.mes.production.mapper.ProdEmployeeMapper;
import com.bory.mes.production.mapper.ProdEmployeeSkillMapper;
import com.bory.mes.production.mapper.ProdTeamMemberMapper;
import com.bory.mes.production.service.IProdEmployeeService;
import com.bory.system.mapper.SysUserMapper;
import com.bory.system.number.service.BusinessNumberService;
import com.bory.system.service.ISysDeleteLogService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 生产人员扩展主档 Service 实现（Q090 / BORY-12-0169）
 * <p>
 * 复用 sys_user 做账号事实源：建档校验用户存在且未建档（一人一档，user_id 唯一），
 * 姓名按 sys_user 中文名称落快照；编码由统一编码中心 PROD_EMPLOYEE 发号
 * （口径对齐 Q089：主键服务端预生成、取号前跑存量流水对齐守卫）。
 * 删除为逻辑删除并连带技能/资质明细；被有效报工单引用（operator_id）或在班组
 * 在组即拒绝 —— 报工是过程事实，不随档案删除漂移。
 * </p>
 *
 * @author bory
 * @date 2026-12-13
 */
@Service
public class ProdEmployeeServiceImpl implements IProdEmployeeService
{
    /** 统一编码中心业务类型（sys_number_rule.rule_code='PROD_EMPLOYEE'） */
    private static final String BUSINESS_TYPE_EMP = "PROD_EMPLOYEE";

    private static final String DEL_EXIST = "0";

    @Autowired
    private ProdEmployeeMapper employeeMapper;

    @Autowired
    private ProdEmployeeSkillMapper skillMapper;

    @Autowired
    private ProdTeamMemberMapper teamMemberMapper;

    @Autowired
    private SysUserMapper sysUserMapper;

    @Autowired
    private BusinessNumberService businessNumberService;

    @Autowired
    private ISysDeleteLogService deleteLogService;

    @Override
    public IPage<ProdEmployee> selectEmployeePage(Page<ProdEmployee> page, ProdEmployee query)
    {
        ProdEmployee q = query == null ? new ProdEmployee() : query;
        LambdaQueryWrapper<ProdEmployee> wrapper = new LambdaQueryWrapper<ProdEmployee>()
                .like(hasText(q.getEmpCode()), ProdEmployee::getEmpCode, q.getEmpCode())
                .like(hasText(q.getEmpName()), ProdEmployee::getEmpName, q.getEmpName())
                .like(hasText(q.getJobType()), ProdEmployee::getJobType, q.getJobType())
                .eq(q.getUserId() != null, ProdEmployee::getUserId, q.getUserId())
                .eq(hasText(q.getStatus()), ProdEmployee::getStatus, q.getStatus())
                .orderByDesc(ProdEmployee::getId);
        IPage<ProdEmployee> result = employeeMapper.selectPage(page, wrapper);
        fillUserNames(result.getRecords());
        fillSkillCounts(result.getRecords());
        return result;
    }

    @Override
    public ProdEmployee selectEmployeeById(Long id)
    {
        if (id == null)
        {
            throw new ServiceException("人员档案ID不能为空");
        }
        ProdEmployee emp = employeeMapper.selectById(id);
        if (emp != null)
        {
            fillUserNames(List.of(emp));
            fillSkillCounts(List.of(emp));
        }
        return emp;
    }

    @Override
    public ProdEmployee selectActiveByUserId(Long userId)
    {
        if (userId == null)
        {
            return null;
        }
        return employeeMapper.selectByUserId(userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProdEmployee createEmployee(ProdEmployee employee, String operator)
    {
        if (employee == null || employee.getUserId() == null)
        {
            throw new ServiceException("系统用户不能为空");
        }
        SysUser user = sysUserMapper.selectById(employee.getUserId());
        if (user == null)
        {
            throw new ServiceException("系统用户不存在或已删除");
        }
        if (employeeMapper.selectByUserId(employee.getUserId()) != null)
        {
            throw new ServiceException("该用户已建立生产人员档案，不能重复建档");
        }
        String status = hasText(employee.getStatus()) ? employee.getStatus() : STATUS_ENABLED;
        assertStatus(status);
        if (hasText(employee.getEmpCode()))
        {
            throw new ServiceException("人员档案编码由编码中心统一发号，请勿传入");
        }

        // 主键由服务端预生成（忽略前端入参）：编码日志可用 business_id 反查档案
        employee.setId(IdWorker.getId());
        employee.setDelFlag(DEL_EXIST);
        employee.setStatus(status);
        employee.setEmpName(hasText(employee.getEmpName()) ? employee.getEmpName() : displayName(user));
        Map<String, Object> numberContext = new HashMap<>(2);
        alignSequenceWithExisting(numberContext);
        employee.setEmpCode(businessNumberService.generate(BUSINESS_TYPE_EMP, numberContext, employee.getId()));
        employee.setCreateBy(operator);
        employee.setUpdateBy(operator);
        employeeMapper.insert(employee);
        employee.setUserName(user.getUserName());
        return employee;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateEmployee(ProdEmployee employee, String operator)
    {
        if (employee == null || employee.getId() == null)
        {
            throw new ServiceException("人员档案ID不能为空");
        }
        ProdEmployee existing = employeeMapper.selectById(employee.getId());
        if (existing == null)
        {
            throw new ServiceException("人员档案不存在或已删除");
        }
        String status = hasText(employee.getStatus()) ? employee.getStatus() : existing.getStatus();
        assertStatus(status);

        ProdEmployee update = new ProdEmployee();
        update.setId(existing.getId());
        // 编码/user_id 不随编辑入参变化：一人一档，换人须删旧档重建
        update.setEmpName(employee.getEmpName());
        update.setJobType(employee.getJobType());
        update.setStatus(status);
        update.setRemark(employee.getRemark());
        update.setUpdateBy(operator);
        employeeMapper.updateById(update);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteEmployeeByIds(Long[] ids)
    {
        if (ids == null || ids.length == 0)
        {
            throw new ServiceException("请选择要删除的人员档案");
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
            throw new ServiceException("请选择要删除的人员档案");
        }
        List<Long> empIds = new ArrayList<>(idSet);
        List<ProdEmployee> employees = employeeMapper.selectBatchIds(empIds);
        if (employees.isEmpty())
        {
            return 0;
        }
        List<Long> userIds = employees.stream().map(ProdEmployee::getUserId)
                .filter(java.util.Objects::nonNull).distinct().toList();
        List<Long> reported = employeeMapper.selectReportReferencedUserIds(userIds);
        if (reported != null && !reported.isEmpty())
        {
            String codes = employees.stream().filter(e -> reported.contains(e.getUserId()))
                    .map(ProdEmployee::getEmpCode).collect(Collectors.joining("、"));
            throw new ServiceException("人员档案【" + codes + "】已被工序报工引用，不允许删除，可改为停用");
        }
        List<Long> inTeam = teamMemberMapper.selectActiveTeamRefEmployeeIds(empIds);
        if (inTeam != null && !inTeam.isEmpty())
        {
            String names = employees.stream().filter(e -> inTeam.contains(e.getId()))
                    .map(ProdEmployee::getEmpName).collect(Collectors.joining("、"));
            throw new ServiceException("人员【" + names + "】仍在班组在组名单中，请先办理离组");
        }
        int count = 0;
        for (ProdEmployee emp : employees)
        {
            Map<String, Object> snapshot = new LinkedHashMap<>();
            snapshot.put("id", emp.getId());
            snapshot.put("empCode", emp.getEmpCode());
            snapshot.put("userId", emp.getUserId());
            snapshot.put("empName", emp.getEmpName());
            snapshot.put("jobType", emp.getJobType());
            snapshot.put("status", emp.getStatus());
            deleteLogService.record("MES", "PROD_EMPLOYEE", emp.getId(), emp.getEmpCode(), snapshot, null, null);
            skillMapper.delete(new LambdaQueryWrapper<ProdEmployeeSkill>()
                    .eq(ProdEmployeeSkill::getEmployeeId, emp.getId()));
            count += employeeMapper.deleteById(emp.getId());
        }
        return count;
    }

    @Override
    public List<ProdEmployeeSkill> selectSkills(Long employeeId, boolean activeOnly)
    {
        if (employeeId == null)
        {
            throw new ServiceException("人员档案ID不能为空");
        }
        return skillMapper.selectList(new LambdaQueryWrapper<ProdEmployeeSkill>()
                .eq(ProdEmployeeSkill::getEmployeeId, employeeId)
                .eq(activeOnly, ProdEmployeeSkill::getStatus, STATUS_ENABLED)
                .orderByDesc(ProdEmployeeSkill::getId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProdEmployeeSkill createSkill(ProdEmployeeSkill skill, String operator)
    {
        if (skill == null || skill.getEmployeeId() == null)
        {
            throw new ServiceException("生产人员不能为空");
        }
        if (employeeMapper.selectById(skill.getEmployeeId()) == null)
        {
            throw new ServiceException("人员档案不存在或已删除");
        }
        assertSkill(skill);
        skill.setId(IdWorker.getId());
        skill.setDelFlag(DEL_EXIST);
        skill.setStatus(hasText(skill.getStatus()) ? skill.getStatus() : STATUS_ENABLED);
        skill.setCreateBy(operator);
        skill.setUpdateBy(operator);
        skillMapper.insert(skill);
        return skill;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateSkill(ProdEmployeeSkill skill, String operator)
    {
        if (skill == null || skill.getId() == null)
        {
            throw new ServiceException("技能/资质明细ID不能为空");
        }
        ProdEmployeeSkill existing = skillMapper.selectById(skill.getId());
        if (existing == null)
        {
            throw new ServiceException("技能/资质明细不存在或已删除");
        }
        assertSkill(skill);
        ProdEmployeeSkill update = new ProdEmployeeSkill();
        update.setId(existing.getId());
        // 明细不随编辑换人：employee_id 不可改
        update.setSkillType(skill.getSkillType());
        update.setSkillName(skill.getSkillName());
        update.setCertNo(skill.getCertNo());
        update.setValidFrom(skill.getValidFrom());
        update.setValidUntil(skill.getValidUntil());
        update.setStatus(hasText(skill.getStatus()) ? skill.getStatus() : existing.getStatus());
        update.setRemark(skill.getRemark());
        update.setUpdateBy(operator);
        skillMapper.updateById(update);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteSkillByIds(Long[] ids)
    {
        if (ids == null || ids.length == 0)
        {
            throw new ServiceException("请选择要删除的技能/资质明细");
        }
        int count = 0;
        for (Long id : ids)
        {
            if (id != null && skillMapper.selectById(id) != null)
            {
                count += skillMapper.deleteById(id);
            }
        }
        return count;
    }

    private void assertStatus(String status)
    {
        if (!STATUS_ENABLED.equals(status) && !STATUS_DISABLED.equals(status))
        {
            throw new ServiceException("状态只能为 ENABLED（启用）或 DISABLED（停用）");
        }
    }

    private void assertSkill(ProdEmployeeSkill skill)
    {
        if (!ProdEmployeeSkill.TYPE_SKILL.equals(skill.getSkillType())
                && !ProdEmployeeSkill.TYPE_QUALIFICATION.equals(skill.getSkillType()))
        {
            throw new ServiceException("明细类型只能为 SKILL（技能）或 QUALIFICATION（资质）");
        }
        if (!hasText(skill.getSkillName()))
        {
            throw new ServiceException("技能/资质名称不能为空");
        }
        String status = hasText(skill.getStatus()) ? skill.getStatus() : STATUS_ENABLED;
        assertStatus(status);
        LocalDate from = skill.getValidFrom();
        LocalDate until = skill.getValidUntil();
        if (from != null && until != null && until.isBefore(from))
        {
            throw new ServiceException("有效期截止不能早于起始");
        }
    }

    /**
     * 通用取号守卫（BORY-12-0119 同口径）：存量档案编码可能来自迁移/手工导入，
     * 序列落后表内最大流水时先抬升下界再发号，避免撞 uk_emp_user / uk_emp_code。
     */
    private void alignSequenceWithExisting(Map<String, Object> numberContext)
    {
        String preview = businessNumberService.preview(BUSINESS_TYPE_EMP, numberContext);
        if (!hasText(preview))
        {
            return;
        }
        int serialSeparator = preview.lastIndexOf('-');
        if (serialSeparator < 0 || serialSeparator == preview.length() - 1)
        {
            return;
        }
        Long maxSerial = employeeMapper.selectMaxEmpSerial(preview.substring(0, serialSeparator + 1));
        if (maxSerial != null && maxSerial > 0)
        {
            businessNumberService.ensureMinimum(BUSINESS_TYPE_EMP, numberContext, maxSerial);
        }
    }

    /** 登录账号回填（sys_user 侧展示列，不落表） */
    private void fillUserNames(List<ProdEmployee> rows)
    {
        if (rows == null || rows.isEmpty())
        {
            return;
        }
        List<Long> userIds = rows.stream().map(ProdEmployee::getUserId)
                .filter(java.util.Objects::nonNull).distinct().toList();
        if (userIds.isEmpty())
        {
            return;
        }
        Map<Long, SysUser> users = sysUserMapper.selectBatchIds(userIds).stream()
                .collect(Collectors.toMap(SysUser::getUserId, u -> u, (a, b) -> a));
        for (ProdEmployee emp : rows)
        {
            SysUser user = users.get(emp.getUserId());
            if (user != null)
            {
                emp.setUserName(user.getUserName());
            }
        }
    }

    /** 技能/资质条数回填（列表展示用，一次批量取） */
    private void fillSkillCounts(List<ProdEmployee> rows)
    {
        if (rows == null || rows.isEmpty())
        {
            return;
        }
        List<Long> empIds = rows.stream().map(ProdEmployee::getId).filter(java.util.Objects::nonNull).toList();
        if (empIds.isEmpty())
        {
            return;
        }
        Map<Long, Long> counts = skillMapper.selectList(new LambdaQueryWrapper<ProdEmployeeSkill>()
                        .select(ProdEmployeeSkill::getEmployeeId)
                        .in(ProdEmployeeSkill::getEmployeeId, empIds)).stream()
                .collect(Collectors.groupingBy(ProdEmployeeSkill::getEmployeeId, Collectors.counting()));
        for (ProdEmployee emp : rows)
        {
            emp.setSkillCount(counts.getOrDefault(emp.getId(), 0L).intValue());
        }
    }

    /** sys_user 展示名口径：中文名称优先，缺省回退登录账号 */
    private static String displayName(SysUser user)
    {
        return hasText(user.getCnName()) ? user.getCnName() : user.getUserName();
    }

    private static boolean hasText(String value)
    {
        return value != null && !value.isBlank();
    }
}
