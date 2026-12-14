package com.bory.hrm.person.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.hrm.person.domain.HrEmployeeSkill;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 员工技能 Mapper（hr_employee_skill）。
 * <p>
 * 单表读写（分页/按ID/条件更新/物理删除）由 MyBatis-Plus BaseMapper + LambdaQueryWrapper 完成；
 * XML 仅承载无法用 wrapper 表达的核验盖章 markVerified——三参（id/companyId/operatorId），
 * 条件 verification_status='PENDING' 保证核验结果只落一次（Ruling AD）。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@Mapper
public interface HrEmployeeSkillMapper extends BaseMapper<HrEmployeeSkill>
{
    /**
     * 核验盖章（三参）：verification_status='VERIFIED'、verified_by/verified_time 与
     * update_by/update_time 由服务端写入；WHERE 带 company_id 与 PENDING 条件，
     * 调用方断言 rows==1，否则视为「技能已核验或不存在」。
     *
     * @param id         技能ID
     * @param companyId  公司ID（跨公司行不可核验）
     * @param operatorId 核验人（BIGINT 审计列）
     * @return 影响行数（!=1 即已核验或不存在）
     */
    int markVerified(@Param("id") Long id,
            @Param("companyId") Long companyId,
            @Param("operatorId") Long operatorId);
}
