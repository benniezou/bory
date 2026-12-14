package com.bory.hrm.person.mapper;

import java.time.LocalDate;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.hrm.person.domain.HrEmployment;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 用工关系 Mapper（hr_employment）。
 * <p>
 * 单表读写（分页/按ID/updateById）全部由 MyBatis-Plus BaseMapper + LambdaQueryWrapper 完成；
 * XML 仅承载无法用 wrapper 表达的半开区间重叠统计：countOverlap 以
 * 「start1 &lt; end2 且 end1 &gt; start2」的 ACTIVE 口径判断同人同公司期间是否重叠，
 * excludeId 支持 update 时排除自身（null 表示不排除）。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@Mapper
public interface HrEmploymentMapper extends BaseMapper<HrEmployment>
{
    /**
     * 统计与 [startDate, endDate) 重叠的 ACTIVE 用工关系数（endDate 为 null 视为长期有效）。
     *
     * @param companyId  公司ID
     * @param employeeId 员工ID
     * @param startDate  待检期间开始（含）
     * @param endDate    待检期间结束（不含），null = 长期有效
     * @param excludeId  排除的用工关系ID（update 时传自身ID；create 传 null）
     * @return 重叠条数（&gt;0 即拒绝）
     */
    long countOverlap(@Param("companyId") Long companyId,
            @Param("employeeId") Long employeeId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("excludeId") Long excludeId);
}
