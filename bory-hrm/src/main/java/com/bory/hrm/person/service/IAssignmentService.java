package com.bory.hrm.person.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.hrm.person.domain.HrEmployeeAssignment;
import com.bory.hrm.person.dto.HrmPersonDtos.AssignmentSaveDTO;
import com.bory.hrm.person.dto.HrmPersonDtos.AssignmentUpdateDTO;

/**
 * 组织任职服务（spec §4.2 hr_employee_assignment）。
 * <p>
 * 唯一性口径：同一员工同期至多一条 ACTIVE PRIMARY（半开区间重叠校验，
 * 服务层 selectActivePrimary / countPrimaryOverlap 兜底，DB 无唯一键）。
 * create 校验顺序：用工关系存在+本公司+ACTIVE+员工匹配 → 类型白名单 →
 * 日期合法 → PRIMARY 同期重叠 → 组织存在+ACTIVE+本公司 → 落库。
 * update 冻结 employeeId/employmentId/changeId/startDate，只允许改
 * orgId/positionId/endDate/assignmentStatus；改 endDate 且仍为 ACTIVE PRIMARY 时
 * 以 excludeId=自身 重跑重叠校验。remove 为逻辑删除并落审计。
 * 审计口径（Ruling L）：BIGINT 审计列显式落 String.valueOf(operatorId)，operatorId 为空即拒绝。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
public interface IAssignmentService
{
    /** 任职分页（本公司 + 可选 employeeId/orgId/assignmentType/assignmentStatus 精确）。 */
    Page<HrEmployeeAssignment> selectPage(Page<HrEmployeeAssignment> page, HrEmployeeAssignment query);

    /** 任职详情（校验公司归属）。 */
    HrEmployeeAssignment getInfo(Long id);

    /** 新建任职（PRIMARY 同期唯一校验 + 组织/用工关系有效性校验，状态默认 ACTIVE）。 */
    HrEmployeeAssignment create(AssignmentSaveDTO dto, Long operatorId);

    /**
     * 修改任职：只允许改 orgId/positionId/endDate/assignmentStatus；
     * employeeId/employmentId/changeId/startDate 冻结沿用库值；
     * 改 endDate 且仍为 ACTIVE PRIMARY 时以 excludeId=自身 重跑同期重叠校验。
     */
    HrEmployeeAssignment update(AssignmentUpdateDTO dto, Long operatorId);

    /** 逻辑删除任职（del_flag=2，保留审计，不物理删除）。 */
    void remove(Long id, Long operatorId);
}
