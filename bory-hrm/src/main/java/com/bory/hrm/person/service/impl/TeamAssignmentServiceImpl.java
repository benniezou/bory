package com.bory.hrm.person.service.impl;

import java.time.LocalDate;
import java.util.Date;
import java.util.Objects;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.hrm.person.domain.HrEmployee;
import com.bory.hrm.person.domain.HrEmployeeTeamAssignment;
import com.bory.hrm.person.domain.HrEmployment;
import com.bory.hrm.person.dto.HrmTeamAssignmentDtos.TeamAssignmentSaveDTO;
import com.bory.hrm.person.dto.HrmTeamAssignmentDtos.TeamAssignmentUpdateDTO;
import com.bory.hrm.person.mapper.HrEmployeeMapper;
import com.bory.hrm.person.mapper.HrEmployeeTeamAssignmentMapper;
import com.bory.hrm.person.mapper.HrEmploymentMapper;
import com.bory.hrm.person.service.ITeamAssignmentService;
import com.bory.hrm.support.HrmCompanyContext;

/**
 * 班组派工服务实现（spec §4.2，Ruling V：以冻结 DDL 为准）。
 * <p>
 * production_team_id 仅逻辑引用生产模块班组主数据：<b>不建 FK、不依赖 bory-mes</b>
 * （跨模块通过 hr_integration_outbox 协作）。
 * create 校验顺序（先全部校验、后写库）：员工存在+本公司 → 用工关系 FOR UPDATE 锁行
 * （Ruling AF：同员工派工按用工行串行化，锁结果即存在+本公司校验）+ACTIVE+员工匹配 →
 * 班组ID必填 → 期间合法 → 同员工同班组 ACTIVE 期间不重叠（countOverlap 自写，
 * 半开区间）→ 落库（assignment_type/source_type 默认 PRIMARY/HRM，状态 ACTIVE）。
 * update 冻结 employeeId/employmentId/assignmentType/sourceType，可改 team/期间/状态；
 * end_date 为稀疏更新（Ruling AE：null 保持原值，V1 不支持通过 edit 清空结束日期），
 * 日期合法性按「结果态」校验（结果态 end 有则 ≥ 结果态 start）；
 * 结果态 ACTIVE 时先锁用工行（Ruling AF）且锁到的用工关系须仍为 ACTIVE，
 * 再一律以 excludeId=自身、待检期间取结果态重跑重叠校验（含 CLOSED→ACTIVE 重开），
 * 以带 id+company_id 条件的稀疏更新落库（rows!=1 即拒绝）。
 * remove 物理删除（本表无 del_flag）。
 * 审计口径（Ruling L）：BIGINT 审计列显式落 String.valueOf(operatorId)，operatorId 为空即拒绝。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@Service
public class TeamAssignmentServiceImpl implements ITeamAssignmentService
{
    /** 派工类型白名单（与 hr_employee_assignment ck_assignment_type 同口径；本表 DDL 无 CHECK，服务层对齐） */
    private static final Set<String> ASSIGNMENT_TYPES = Set.of("PRIMARY", "PART_TIME", "TEMPORARY");

    /** 派工状态白名单 */
    private static final Set<String> ASSIGNMENT_STATUSES = Set.of("ACTIVE", "CLOSED");

    private static final String TYPE_PRIMARY = "PRIMARY";

    private static final String STATUS_ACTIVE = "ACTIVE";

    private static final String SOURCE_HRM = "HRM";

    private final HrEmployeeTeamAssignmentMapper teamAssignmentMapper;

    private final HrEmployeeMapper employeeMapper;

    private final HrEmploymentMapper employmentMapper;

    private final HrmCompanyContext companyContext;

    public TeamAssignmentServiceImpl(HrEmployeeTeamAssignmentMapper teamAssignmentMapper,
                                     HrEmployeeMapper employeeMapper,
                                     HrEmploymentMapper employmentMapper,
                                     HrmCompanyContext companyContext)
    {
        this.teamAssignmentMapper = teamAssignmentMapper;
        this.employeeMapper = employeeMapper;
        this.employmentMapper = employmentMapper;
        this.companyContext = companyContext;
    }

    @Override
    public Page<HrEmployeeTeamAssignment> selectPage(Page<HrEmployeeTeamAssignment> page,
            HrEmployeeTeamAssignment query)
    {
        Long companyId = companyContext.getCompanyId();
        HrEmployeeTeamAssignment q = query == null ? new HrEmployeeTeamAssignment() : query;
        LambdaQueryWrapper<HrEmployeeTeamAssignment> wrapper =
                Wrappers.<HrEmployeeTeamAssignment>lambdaQuery()
                        .eq(HrEmployeeTeamAssignment::getCompanyId, companyId)
                        .eq(q.getEmployeeId() != null,
                                HrEmployeeTeamAssignment::getEmployeeId, q.getEmployeeId())
                        .eq(q.getProductionTeamId() != null,
                                HrEmployeeTeamAssignment::getProductionTeamId, q.getProductionTeamId())
                        .eq(StringUtils.hasText(q.getAssignmentStatus()),
                                HrEmployeeTeamAssignment::getAssignmentStatus, q.getAssignmentStatus())
                        .orderByDesc(HrEmployeeTeamAssignment::getStartDate)
                        .orderByDesc(HrEmployeeTeamAssignment::getId);
        return teamAssignmentMapper.selectPage(page, wrapper);
    }

    @Override
    public HrEmployeeTeamAssignment getInfo(Long id)
    {
        Long companyId = companyContext.getCompanyId();
        HrEmployeeTeamAssignment assignment = id == null ? null : teamAssignmentMapper.selectById(id);
        if (assignment == null
                || (assignment.getCompanyId() != null && !companyId.equals(assignment.getCompanyId())))
        {
            throw new ServiceException("班组派工不存在");
        }
        return assignment;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public HrEmployeeTeamAssignment create(TeamAssignmentSaveDTO dto, Long operatorId)
    {
        String operator = requireOperator(operatorId);
        Long companyId = companyContext.getCompanyId();
        // 1. 员工：存在 + 本公司
        if (dto.getEmployeeId() == null)
        {
            throw new ServiceException("员工ID不能为空");
        }
        HrEmployee employee = employeeMapper.selectById(dto.getEmployeeId());
        if (employee == null
                || (employee.getCompanyId() != null && !companyId.equals(employee.getCompanyId())))
        {
            throw new ServiceException("员工不存在");
        }
        // 2. 用工关系：FOR UPDATE 锁行（Ruling AF：同员工并发派工经用工行串行化；
        //    公司守卫由 SQL 承担，锁结果即「存在 + 本公司」校验）+ ACTIVE + 员工匹配
        HrEmployment employment = dto.getEmploymentId() == null
                ? null : employmentMapper.selectByIdForUpdate(dto.getEmploymentId(), companyId);
        if (employment == null)
        {
            throw new ServiceException("用工关系不存在");
        }
        if (!STATUS_ACTIVE.equals(employment.getEmploymentStatus()))
        {
            throw new ServiceException("仅生效中的用工关系可变更班组派工");
        }
        if (!Objects.equals(employment.getEmployeeId(), dto.getEmployeeId()))
        {
            throw new ServiceException("派工员工与用工关系所属员工不一致");
        }
        // 3. 班组：逻辑引用，必填（不建 FK、不依赖 bory-mes）
        if (dto.getProductionTeamId() == null)
        {
            throw new ServiceException("生产班组ID不能为空");
        }
        // 4. 类型白名单（默认 PRIMARY）
        String assignmentType = dto.getAssignmentType() == null
                ? TYPE_PRIMARY : dto.getAssignmentType();
        if (!ASSIGNMENT_TYPES.contains(assignmentType))
        {
            throw new ServiceException("派工类型非法（仅支持 PRIMARY/PART_TIME/TEMPORARY）");
        }
        // 5. 日期合法
        LocalDate startDate = dto.getStartDate();
        if (startDate == null)
        {
            throw new ServiceException("开始日期不能为空");
        }
        LocalDate endDate = dto.getEndDate();
        if (endDate != null && endDate.isBefore(startDate))
        {
            throw new ServiceException("结束日期不能早于开始日期");
        }
        // 6. 同员工同班组 ACTIVE 期间不得重叠（用工行已在步骤 2 加锁，Ruling AF；create 无自身可排除）
        if (teamAssignmentMapper.countOverlap(companyId, dto.getEmployeeId(),
                dto.getProductionTeamId(), startDate, endDate, null) > 0)
        {
            throw new ServiceException("该员工在此期间已存在同班组的有效派工");
        }
        if (dto.getSourceType() != null && !StringUtils.hasText(dto.getSourceType()))
        {
            throw new ServiceException("来源类型不能为空");
        }
        // 7. 落库（默认 PRIMARY/HRM/ACTIVE）
        HrEmployeeTeamAssignment assignment = new HrEmployeeTeamAssignment();
        assignment.setCompanyId(companyId);
        assignment.setEmployeeId(dto.getEmployeeId());
        assignment.setEmploymentId(dto.getEmploymentId());
        assignment.setProductionTeamId(dto.getProductionTeamId());
        assignment.setAssignmentType(assignmentType);
        assignment.setStartDate(startDate);
        assignment.setEndDate(endDate);
        assignment.setAssignmentStatus(STATUS_ACTIVE);
        assignment.setSourceType(dto.getSourceType() == null ? SOURCE_HRM : dto.getSourceType());
        assignment.setRemark(dto.getRemark());
        assignment.setCreateBy(operator);
        assignment.setUpdateBy(operator);
        teamAssignmentMapper.insert(assignment);
        return assignment;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public HrEmployeeTeamAssignment update(TeamAssignmentUpdateDTO dto, Long operatorId)
    {
        String operator = requireOperator(operatorId);
        if (dto.getId() == null)
        {
            throw new ServiceException("派工ID不能为空");
        }
        Long companyId = companyContext.getCompanyId();
        HrEmployeeTeamAssignment existing = teamAssignmentMapper.selectById(dto.getId());
        if (existing == null
                || (existing.getCompanyId() != null && !companyId.equals(existing.getCompanyId())))
        {
            throw new ServiceException("班组派工不存在");
        }
        // 结果态装配（null = 沿用库值）
        Long productionTeamId = dto.getProductionTeamId() == null
                ? existing.getProductionTeamId() : dto.getProductionTeamId();
        LocalDate effectiveStart = dto.getStartDate() == null ? existing.getStartDate() : dto.getStartDate();
        LocalDate effectiveEnd = dto.getEndDate() == null ? existing.getEndDate() : dto.getEndDate();
        String status = dto.getAssignmentStatus() == null
                ? existing.getAssignmentStatus() : dto.getAssignmentStatus();
        if (!ASSIGNMENT_STATUSES.contains(status))
        {
            throw new ServiceException("派工状态非法（仅支持 ACTIVE/CLOSED）");
        }
        // 日期合法：按「结果态」校验（Ruling AE 稀疏更新：dto 未传则沿用库值；
        // 结果态 end 为 null 即长期有效，恒合法；否则 end 不得早于结果态 start）
        if (effectiveEnd != null && effectiveStart != null && effectiveEnd.isBefore(effectiveStart))
        {
            throw new ServiceException("结束日期不能早于开始日期");
        }
        // 结果态 ACTIVE：先锁用工行（Ruling AF：同员工改期/重开经用工行串行化，锁结果即存在校验），
        // 锁到的用工关系须仍为 ACTIVE（ENDED 用工不得承载派工变更），
        // 再一律以 excludeId=自身、待检期间为结果态重跑同班组期间重叠校验（含重开与改期两种入口）
        if (STATUS_ACTIVE.equals(status))
        {
            HrEmployment lockedEmployment = existing.getEmploymentId() == null
                    ? null : employmentMapper.selectByIdForUpdate(existing.getEmploymentId(), companyId);
            if (lockedEmployment == null)
            {
                throw new ServiceException("用工关系不存在");
            }
            if (!STATUS_ACTIVE.equals(lockedEmployment.getEmploymentStatus()))
            {
                throw new ServiceException("仅生效中的用工关系可变更班组派工");
            }
            if (teamAssignmentMapper.countOverlap(companyId, existing.getEmployeeId(),
                    productionTeamId, effectiveStart, effectiveEnd, existing.getId()) > 0)
            {
                throw new ServiceException("该员工在此期间已存在同班组的有效派工");
            }
        }
        // 稀疏 patch 条件更新：employeeId/employmentId/assignmentType/sourceType 冻结列绝不进 SET
        HrEmployeeTeamAssignment patch = new HrEmployeeTeamAssignment();
        patch.setId(existing.getId());
        if (dto.getProductionTeamId() != null)
        {
            patch.setProductionTeamId(dto.getProductionTeamId());
        }
        if (dto.getStartDate() != null)
        {
            patch.setStartDate(dto.getStartDate());
        }
        // end_date 稀疏更新（Ruling AE）：null 保持原值；V1 不支持通过 edit 清空结束日期
        if (dto.getEndDate() != null)
        {
            patch.setEndDate(dto.getEndDate());
        }
        if (dto.getAssignmentStatus() != null)
        {
            patch.setAssignmentStatus(dto.getAssignmentStatus());
        }
        patch.setUpdateBy(operator);
        patch.setGmtModified(new Date());
        int rows = teamAssignmentMapper.update(patch, Wrappers.<HrEmployeeTeamAssignment>lambdaUpdate()
                .eq(HrEmployeeTeamAssignment::getId, existing.getId())
                .eq(HrEmployeeTeamAssignment::getCompanyId, companyId));
        if (rows != 1)
        {
            throw new ServiceException("班组派工不存在或已变更，请刷新后重试");
        }
        // 出参以预检实体装配新值返回，免额外回查
        existing.setProductionTeamId(productionTeamId);
        existing.setStartDate(effectiveStart);
        existing.setEndDate(effectiveEnd);
        existing.setAssignmentStatus(status);
        existing.setUpdateBy(operator);
        existing.setGmtModified(patch.getGmtModified());
        return existing;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id, Long operatorId)
    {
        requireOperator(operatorId);
        Long companyId = companyContext.getCompanyId();
        HrEmployeeTeamAssignment existing = id == null ? null : teamAssignmentMapper.selectById(id);
        if (existing == null
                || (existing.getCompanyId() != null && !companyId.equals(existing.getCompanyId())))
        {
            throw new ServiceException("班组派工不存在");
        }
        // 该表无 del_flag：物理删除（Ruling V）
        teamAssignmentMapper.deleteById(existing.getId());
    }

    /**
     * 操作人必填：operatorId 为空时若放任 BoryMetaObjectHandler 兜底，
     * 会向 hr_* 的 BIGINT 审计列写账号名（如 'admin'），触发 MySQL 1366。
     */
    private static String requireOperator(Long operatorId)
    {
        if (operatorId == null)
        {
            throw new ServiceException("操作人不能为空");
        }
        return String.valueOf(operatorId);
    }
}
