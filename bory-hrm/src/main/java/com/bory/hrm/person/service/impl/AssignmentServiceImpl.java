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
import com.bory.hrm.organization.domain.HrOrg;
import com.bory.hrm.organization.mapper.HrOrgMapper;
import com.bory.hrm.person.domain.HrEmployeeAssignment;
import com.bory.hrm.person.domain.HrEmployment;
import com.bory.hrm.person.dto.HrmPersonDtos.AssignmentSaveDTO;
import com.bory.hrm.person.dto.HrmPersonDtos.AssignmentUpdateDTO;
import com.bory.hrm.person.mapper.HrEmployeeAssignmentMapper;
import com.bory.hrm.person.mapper.HrEmploymentMapper;
import com.bory.hrm.person.service.IAssignmentService;
import com.bory.hrm.support.HrmCompanyContext;

/**
 * 组织任职服务实现（spec §4.2，PRIMARY 同期唯一）。
 * <p>
 * 唯一性口径：同一员工同期至多一条 ACTIVE PRIMARY。DB 无唯一键可表达，
 * 由 selectActivePrimary（当前主职）与 countPrimaryOverlap（半开区间重叠统计，
 * 支持 excludeId 排除自身）在服务层兜底。
 * create 校验顺序（先全部校验、后写库）：用工关系存在+本公司+ACTIVE+员工匹配 →
 * 类型白名单 → 日期合法 → PRIMARY 同期重叠 → 组织存在+ACTIVE+本公司 → 落库（默认 ACTIVE）。
 * update 冻结 employee_id/employment_id/change_id/start_date（稀疏 patch 绝不进 SET），
 * 只允许改 orgId/positionId/endDate/assignmentStatus；改 endDate 且仍为 ACTIVE PRIMARY 时
 * 以 excludeId=自身 重跑重叠校验；以带 id+company_id 条件的更新落库（rows!=1 即拒绝）。
 * remove 逻辑删除（del_flag=2）并落审计，不物理删除。
 * 审计口径（Ruling L）：BIGINT 审计列显式落 String.valueOf(operatorId)，operatorId 为空即拒绝。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@Service
public class AssignmentServiceImpl implements IAssignmentService
{
    /** 任职类型白名单（与 DDL ck_assignment_type 同口径） */
    private static final Set<String> ASSIGNMENT_TYPES = Set.of("PRIMARY", "PART_TIME", "TEMPORARY");

    /** 任职状态白名单（update 可显式关闭） */
    private static final Set<String> ASSIGNMENT_STATUSES = Set.of("ACTIVE", "CLOSED");

    private static final String TYPE_PRIMARY = "PRIMARY";

    private static final String STATUS_ACTIVE = "ACTIVE";

    private final HrEmployeeAssignmentMapper assignmentMapper;

    private final HrEmploymentMapper employmentMapper;

    private final HrOrgMapper orgMapper;

    private final HrmCompanyContext companyContext;

    public AssignmentServiceImpl(HrEmployeeAssignmentMapper assignmentMapper,
                                 HrEmploymentMapper employmentMapper,
                                 HrOrgMapper orgMapper,
                                 HrmCompanyContext companyContext)
    {
        this.assignmentMapper = assignmentMapper;
        this.employmentMapper = employmentMapper;
        this.orgMapper = orgMapper;
        this.companyContext = companyContext;
    }

    @Override
    public Page<HrEmployeeAssignment> selectPage(Page<HrEmployeeAssignment> page, HrEmployeeAssignment query)
    {
        Long companyId = companyContext.getCompanyId();
        HrEmployeeAssignment q = query == null ? new HrEmployeeAssignment() : query;
        LambdaQueryWrapper<HrEmployeeAssignment> wrapper = Wrappers.<HrEmployeeAssignment>lambdaQuery()
                .eq(HrEmployeeAssignment::getCompanyId, companyId)
                .eq(q.getEmployeeId() != null, HrEmployeeAssignment::getEmployeeId, q.getEmployeeId())
                .eq(q.getOrgId() != null, HrEmployeeAssignment::getOrgId, q.getOrgId())
                .eq(StringUtils.hasText(q.getAssignmentType()),
                        HrEmployeeAssignment::getAssignmentType, q.getAssignmentType())
                .eq(StringUtils.hasText(q.getAssignmentStatus()),
                        HrEmployeeAssignment::getAssignmentStatus, q.getAssignmentStatus())
                .orderByDesc(HrEmployeeAssignment::getStartDate)
                .orderByDesc(HrEmployeeAssignment::getId);
        return assignmentMapper.selectPage(page, wrapper);
    }

    @Override
    public HrEmployeeAssignment getInfo(Long id)
    {
        Long companyId = companyContext.getCompanyId();
        HrEmployeeAssignment assignment = id == null ? null : assignmentMapper.selectById(id);
        if (assignment == null
                || (assignment.getCompanyId() != null && !companyId.equals(assignment.getCompanyId())))
        {
            throw new ServiceException("任职记录不存在");
        }
        return assignment;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public HrEmployeeAssignment create(AssignmentSaveDTO dto, Long operatorId)
    {
        String operator = requireOperator(operatorId);
        Long companyId = companyContext.getCompanyId();
        // 1. 用工关系：存在 + 本公司 + ACTIVE + 员工匹配
        if (dto.getEmployeeId() == null)
        {
            throw new ServiceException("员工ID不能为空");
        }
        HrEmployment employment = dto.getEmploymentId() == null
                ? null : employmentMapper.selectById(dto.getEmploymentId());
        if (employment == null
                || (employment.getCompanyId() != null && !companyId.equals(employment.getCompanyId()))
                || !STATUS_ACTIVE.equals(employment.getEmploymentStatus()))
        {
            throw new ServiceException("用工关系不存在或已结束");
        }
        if (!Objects.equals(employment.getEmployeeId(), dto.getEmployeeId()))
        {
            throw new ServiceException("任职员工与用工关系所属员工不一致");
        }
        // 2. 类型白名单（与 DDL ck_assignment_type 同口径）
        if (!ASSIGNMENT_TYPES.contains(dto.getAssignmentType()))
        {
            throw new ServiceException("任职类型非法（仅支持 PRIMARY/PART_TIME/TEMPORARY）");
        }
        // 3. 日期合法（end_date 含；DDL ck_assignment_period：end_date >= start_date）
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
        // 4. PRIMARY 同期唯一：新 [start,end) 与旧 [oldStart,oldEnd or ∞) 重叠即拒绝
        if (TYPE_PRIMARY.equals(dto.getAssignmentType()))
        {
            HrEmployeeAssignment activePrimary = assignmentMapper.selectActivePrimary(companyId, dto.getEmployeeId());
            if (activePrimary != null && overlaps(activePrimary, startDate, endDate))
            {
                throw new ServiceException("该员工同期已存在主要任职");
            }
        }
        // 5. 组织：存在 + ACTIVE + 本公司
        HrOrg org = dto.getOrgId() == null ? null : orgMapper.selectById(dto.getOrgId());
        if (org == null || !STATUS_ACTIVE.equals(org.getStatus())
                || (org.getCompanyId() != null && !companyId.equals(org.getCompanyId())))
        {
            throw new ServiceException("组织不存在或已停用");
        }
        // 6. 落库（默认 ACTIVE，直建任职无 change_id）
        HrEmployeeAssignment assignment = new HrEmployeeAssignment();
        assignment.setCompanyId(companyId);
        assignment.setEmployeeId(dto.getEmployeeId());
        assignment.setEmploymentId(dto.getEmploymentId());
        assignment.setOrgId(dto.getOrgId());
        assignment.setPositionId(dto.getPositionId());
        assignment.setAssignmentType(dto.getAssignmentType());
        assignment.setStartDate(startDate);
        assignment.setEndDate(endDate);
        assignment.setAssignmentStatus(STATUS_ACTIVE);
        assignment.setChangeId(null);
        assignment.setCreateBy(operator);
        assignment.setUpdateBy(operator);
        assignmentMapper.insert(assignment);
        return assignment;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public HrEmployeeAssignment update(AssignmentUpdateDTO dto, Long operatorId)
    {
        String operator = requireOperator(operatorId);
        if (dto.getId() == null)
        {
            throw new ServiceException("任职记录ID不能为空");
        }
        Long companyId = companyContext.getCompanyId();
        HrEmployeeAssignment existing = assignmentMapper.selectById(dto.getId());
        if (existing == null
                || (existing.getCompanyId() != null && !companyId.equals(existing.getCompanyId())))
        {
            throw new ServiceException("任职记录不存在");
        }
        String status = dto.getAssignmentStatus() == null
                ? existing.getAssignmentStatus() : dto.getAssignmentStatus();
        if (!ASSIGNMENT_STATUSES.contains(status))
        {
            throw new ServiceException("任职状态非法（仅支持 ACTIVE/CLOSED）");
        }
        Long orgId = dto.getOrgId() == null ? existing.getOrgId() : dto.getOrgId();
        if (!Objects.equals(orgId, existing.getOrgId()))
        {
            HrOrg org = orgMapper.selectById(orgId);
            if (org == null || !STATUS_ACTIVE.equals(org.getStatus())
                    || (org.getCompanyId() != null && !companyId.equals(org.getCompanyId())))
            {
                throw new ServiceException("组织不存在或已停用");
            }
        }
        LocalDate endDate = dto.getEndDate();
        if (endDate != null && existing.getStartDate() != null && endDate.isBefore(existing.getStartDate()))
        {
            throw new ServiceException("结束日期不能早于开始日期");
        }
        // 改 endDate 且仍为 ACTIVE PRIMARY：以 excludeId=自身 重跑同期重叠校验
        boolean datesChanged = !Objects.equals(endDate, existing.getEndDate());
        if (TYPE_PRIMARY.equals(existing.getAssignmentType()) && STATUS_ACTIVE.equals(status) && datesChanged
                && assignmentMapper.countPrimaryOverlap(companyId, existing.getEmployeeId(),
                        existing.getStartDate(), endDate, existing.getId()) > 0)
        {
            throw new ServiceException("该员工同期已存在主要任职");
        }
        // 稀疏 patch 条件更新：SET 仅 orgId/positionId/endDate/assignmentStatus + updateBy；
        // employeeId/employmentId/changeId/startDate 冻结列绝不进 SET
        HrEmployeeAssignment patch = new HrEmployeeAssignment();
        patch.setId(existing.getId());
        patch.setOrgId(orgId);
        if (dto.getPositionId() != null)
        {
            patch.setPositionId(dto.getPositionId());
        }
        patch.setEndDate(endDate);
        patch.setAssignmentStatus(status);
        patch.setUpdateBy(operator);
        patch.setGmtModified(new Date());
        int rows = assignmentMapper.update(patch, Wrappers.<HrEmployeeAssignment>lambdaUpdate()
                .eq(HrEmployeeAssignment::getId, existing.getId())
                .eq(HrEmployeeAssignment::getCompanyId, companyId));
        if (rows != 1)
        {
            throw new ServiceException("任职记录不存在或已变更，请刷新后重试");
        }
        // 出参以预检实体装配新值返回，免额外回查
        existing.setOrgId(orgId);
        if (dto.getPositionId() != null)
        {
            existing.setPositionId(dto.getPositionId());
        }
        existing.setEndDate(endDate);
        existing.setAssignmentStatus(status);
        existing.setUpdateBy(operator);
        existing.setGmtModified(patch.getGmtModified());
        return existing;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id, Long operatorId)
    {
        String operator = requireOperator(operatorId);
        Long companyId = companyContext.getCompanyId();
        HrEmployeeAssignment existing = id == null ? null : assignmentMapper.selectById(id);
        if (existing == null
                || (existing.getCompanyId() != null && !companyId.equals(existing.getCompanyId())))
        {
            throw new ServiceException("任职记录不存在");
        }
        // 逻辑删除走实体重载：deleteById(entity) 的 UPDATE 会带上 update_by/update_time
        HrEmployeeAssignment del = new HrEmployeeAssignment();
        del.setId(existing.getId());
        del.setUpdateBy(operator);
        del.setGmtModified(new Date());
        assignmentMapper.deleteById(del);
    }

    /**
     * 半开区间重叠判定：新 [start, end) 与旧 [oldStart, oldEnd or ∞) 重叠即 true。
     * end/oldEnd 为 null 视为长期有效；旧 startDate 异常为空时按重叠处理（宁可误拒不放行）。
     */
    private static boolean overlaps(HrEmployeeAssignment primary, LocalDate startDate, LocalDate endDate)
    {
        if (primary.getStartDate() == null)
        {
            return true;
        }
        boolean oldStartsBeforeNewEnd = endDate == null || primary.getStartDate().isBefore(endDate);
        boolean newStartsBeforeOldEnd = primary.getEndDate() == null || startDate.isBefore(primary.getEndDate());
        return oldStartsBeforeNewEnd && newStartsBeforeOldEnd;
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
