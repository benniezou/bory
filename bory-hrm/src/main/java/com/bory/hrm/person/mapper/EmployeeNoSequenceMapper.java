package com.bory.hrm.person.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.hrm.person.domain.EmployeeNoSequence;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 分类工号序列 Mapper（hr_employee_no_sequence，按 number_type + number_period 唯一）。
 * <p>
 * 取号三条语句全部在 XML 显式列，禁止 SELECT *：lockByTypeAndPeriod 是
 * SELECT ... FOR UPDATE（必须在事务内调用），bumpValue 与取号同事务使 current_value+1
 * 串行化；insertDefault 为 INSERT IGNORE 惰性建行（唯一键兜底并发首建）。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@Mapper
public interface EmployeeNoSequenceMapper extends BaseMapper<EmployeeNoSequence>
{
    /** 锁定并读取某类型、某期间的序列行（SELECT ... FOR UPDATE），不含则返回 null。 */
    EmployeeNoSequence lockByTypeAndPeriod(@Param("numberType") String numberType,
            @Param("numberPeriod") String numberPeriod);

    /** 惰性建行：初始 current_value=0、width 由调用方指定、status=ACTIVE，已存在则静默跳过。 */
    int insertDefault(@Param("id") Long id, @Param("numberType") String numberType,
            @Param("numberPeriod") String numberPeriod, @Param("prefix") String prefix,
            @Param("width") int width);

    /** 当前值 +1（与 lockByTypeAndPeriod 同事务，行锁内串行推进）。 */
    int bumpValue(@Param("numberType") String numberType, @Param("numberPeriod") String numberPeriod);
}
