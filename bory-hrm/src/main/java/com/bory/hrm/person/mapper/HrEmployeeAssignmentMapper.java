package com.bory.hrm.person.mapper;

import java.time.LocalDate;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.hrm.person.domain.HrEmployeeAssignment;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 组织任职 Mapper（hr_employee_assignment）。
 * <p>
 * 单表读写（分页/按ID/逻辑删除/条件更新）由 MyBatis-Plus BaseMapper + LambdaQueryWrapper 完成；
 * XML 仅承载三条无法用 wrapper 表达的语句：
 * selectActivePrimary（取当前 ACTIVE PRIMARY）、countPrimaryOverlap（半开区间重叠统计，
 * 支持 excludeId 排除自身）与 closePrimary（关闭旧主职，三参 Ruling B：id/endDate/operatorId，
 * end_date 置为生效日前一天）。PRIMARY 唯一性在 DB 层无唯一键可表达，由服务层这两条查询兜底。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@Mapper
public interface HrEmployeeAssignmentMapper extends BaseMapper<HrEmployeeAssignment>
{
    /**
     * 取员工当前 ACTIVE 的主职任职（start_date 最新一条；「同期唯一」由服务层校验保证）。
     *
     * @param companyId  公司ID
     * @param employeeId 员工ID
     * @return 当前 PRIMARY 任职；无则 null
     */
    HrEmployeeAssignment selectActivePrimary(@Param("companyId") Long companyId,
            @Param("employeeId") Long employeeId);

    /**
     * 统计与 [startDate, endDate) 重叠的 ACTIVE PRIMARY 任职数（endDate 为 null 视为长期有效）。
     *
     * @param companyId  公司ID
     * @param employeeId 员工ID
     * @param startDate  待检期间开始（含）
     * @param endDate    待检期间结束（不含），null = 长期有效
     * @param excludeId  排除的任职ID（update 时传自身ID；create/execute 传当前主职ID或 null）
     * @return 重叠条数（&gt;0 即拒绝）
     */
    long countPrimaryOverlap(@Param("companyId") Long companyId,
            @Param("employeeId") Long employeeId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("excludeId") Long excludeId);

    /**
     * 关闭旧主职（Ruling B 三参）：assignment_status='CLOSED'、end_date=生效日前一天，
     * 同时推进 update_by/update_time。
     *
     * @param id         任职ID
     * @param endDate    关闭日（含；= 异动生效日前一天）
     * @param operatorId 操作人（BIGINT 审计列）
     */
    void closePrimary(@Param("id") Long id,
            @Param("endDate") LocalDate endDate,
            @Param("operatorId") Long operatorId);
}
