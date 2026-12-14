package com.bory.hrm.person.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.hrm.person.domain.HrEmployeeTeamAssignment;
import com.bory.hrm.person.dto.HrmTeamAssignmentDtos.TeamAssignmentSaveDTO;
import com.bory.hrm.person.dto.HrmTeamAssignmentDtos.TeamAssignmentUpdateDTO;

/**
 * 班组派工服务（spec §4.2 hr_employee_team_assignment）。
 * <p>
 * production_team_id 仅逻辑引用生产班组主数据（不建 FK、不依赖 bory-mes）。
 * create 校验顺序：员工存在+本公司 → 用工关系存在+本公司+ACTIVE+员工匹配 →
 * production_team_id 必填 → 期间合法 → 同员工同班组 ACTIVE 期间不重叠（countOverlap）→
 * 落库（assignment_type/source_type 默认 PRIMARY/HRM，状态 ACTIVE）。
 * update 可改 team/期间/状态（稀疏条件更新 rows==1），结果态 ACTIVE 时以 excludeId=自身
 * 重跑重叠校验；remove 物理删除（DDL 无 del_flag）。
 * 写路径均以 Long operatorId 为末参（Ruling U/L）。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
public interface ITeamAssignmentService
{
    /** 派工分页（本公司 + 可选 employeeId/productionTeamId/assignmentStatus 过滤）。 */
    Page<HrEmployeeTeamAssignment> selectPage(Page<HrEmployeeTeamAssignment> page,
            HrEmployeeTeamAssignment query);

    /** 派工详情（校验公司归属）。 */
    HrEmployeeTeamAssignment getInfo(Long id);

    /** 新建派工（校验链 → 期间重叠 → 落库，默认 PRIMARY/HRM/ACTIVE）。 */
    HrEmployeeTeamAssignment create(TeamAssignmentSaveDTO dto, Long operatorId);

    /** 修改派工（可改 team/期间/状态；期间变化以 excludeId=自身重跑重叠；rows==1）。 */
    HrEmployeeTeamAssignment update(TeamAssignmentUpdateDTO dto, Long operatorId);

    /** 删除派工（物理删除，DDL 无逻辑删除列）。 */
    void remove(Long id, Long operatorId);
}
