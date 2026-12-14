package com.bory.hrm.person.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.hrm.person.domain.HrEmployeeNoSequence;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 分类工号序列 Mapper（hr_employee_no_sequence）。
 * <p>
 * 取号三条语句全部在 XML 显式列，禁止 SELECT *：lockByCompanyAndType 是
 * SELECT ... FOR UPDATE（必须在事务内调用），bumpValue 与取号同事务使 current_value+1
 * 串行化；insertDefault 为 INSERT IGNORE 惰性建行（唯一键兜底并发首建）。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@Mapper
public interface HrEmployeeNoSequenceMapper extends BaseMapper<HrEmployeeNoSequence>
{
    /** 锁定并读取公司某类型的序列行（SELECT ... FOR UPDATE），不含则返回 null。 */
    HrEmployeeNoSequence lockByCompanyAndType(@Param("companyId") Long companyId,
            @Param("numberType") String numberType);

    /** 惰性建行：初始 current_value=0、number_width=6、status=ACTIVE，已存在则静默跳过。 */
    int insertDefault(@Param("id") Long id, @Param("companyId") Long companyId,
            @Param("numberType") String numberType, @Param("prefix") String prefix);

    /** 当前值 +1（与 lockByCompanyAndType 同事务，行锁内串行推进）。 */
    int bumpValue(@Param("companyId") Long companyId, @Param("numberType") String numberType);
}
