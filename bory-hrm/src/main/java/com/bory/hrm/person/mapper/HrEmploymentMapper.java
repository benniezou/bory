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
 * XML 承载无法用 wrapper 表达的两类语句：selectByIdForUpdate 以 FOR UPDATE 锁用工行
 * （Ruling AF：同员工班组派工并发创建/改期先锁用工行再校验重叠，实现按行串行化），
 * countOverlap 以「start1 &lt; end2 且 end1 &gt; start2」的 ACTIVE 口径判断同人同公司期间是否重叠，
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
     * 按ID取用工关系并加行锁（Ruling AF）：company_id 守卫跨公司单据，
     * FOR UPDATE 使同员工的并发班组派工（双击/并发 create 或改期）串行化，
     * 后到请求等待前事务提交后再做 countOverlap，从而看不到对方未提交行也不会双写重叠。
     *
     * @param id        用工关系ID
     * @param companyId 公司ID（跨公司 ID 不可见）
     * @return 用工关系（含全部列）；不存在、已逻辑删除（del_flag!=0）或非本公司返回 null
     */
    HrEmployment selectByIdForUpdate(@Param("id") Long id,
            @Param("companyId") Long companyId);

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
