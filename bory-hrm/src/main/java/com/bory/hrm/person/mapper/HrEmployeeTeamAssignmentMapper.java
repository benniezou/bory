package com.bory.hrm.person.mapper;

import java.time.LocalDate;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.hrm.person.domain.HrEmployeeTeamAssignment;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 班组派工 Mapper（hr_employee_team_assignment）。
 * <p>
 * 单表读写（分页/按ID/物理删除/条件更新）由 MyBatis-Plus BaseMapper + LambdaQueryWrapper 完成；
 * XML 仅承载同员工同班组 ACTIVE 记录的半开区间重叠统计 countOverlap
 * （start1 &lt; end2 且 end1 &gt; start2，支持 excludeId 排除自身）。
 * production_team_id 仅逻辑引用，不建 FK、不依赖 bory-mes。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@Mapper
public interface HrEmployeeTeamAssignmentMapper extends BaseMapper<HrEmployeeTeamAssignment>
{
    /**
     * 统计与 [startDate, endDate) 重叠的 ACTIVE 派工数（同公司同员工同班组；endDate 为 null 视为长期有效）。
     *
     * @param companyId        公司ID
     * @param employeeId       员工ID
     * @param productionTeamId 生产班组ID
     * @param startDate        待检期间开始（含）
     * @param endDate          待检期间结束（不含），null = 长期有效
     * @param excludeId        排除的派工ID（update 时传自身ID；create 传 null）
     * @return 重叠条数（&gt;0 即拒绝）
     */
    long countOverlap(@Param("companyId") Long companyId,
            @Param("employeeId") Long employeeId,
            @Param("productionTeamId") Long productionTeamId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("excludeId") Long excludeId);
}
