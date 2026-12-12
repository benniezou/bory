package com.bory.system.number.mapper;

import org.apache.ibatis.annotations.Param;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.system.number.domain.SysNumberSequence;

/**
 * 统一业务编码流水号 Mapper
 * <p>
 * 并发安全依赖唯一键 uk_rule_sequence_period (rule_id, sequence_key, period_key)：
 * 原子递增走 INSERT ... ON DUPLICATE KEY UPDATE，同键请求在行锁上串行，不使用 SELECT MAX()。
 *
 * @author bory
 */
public interface SysNumberSequenceMapper extends BaseMapper<SysNumberSequence>
{
    /**
     * 原子分配：行不存在时以 startValue 插入（本次分配 startValue），
     * 存在时 current_value + step（本次分配递增后的值）。必须在事务内调用。
     *
     * @param id          雪花主键（首次插入用）
     * @param ruleId      规则版本ID
     * @param sequenceKey 流水范围键
     * @param periodKey   周期键
     * @param startValue  起始值（首个分配值）
     * @param step        递增步长
     * @return 受影响行数（1 插入 / 2 更新），仅用于诊断
     */
    int insertOrIncrement(@Param("id") Long id, @Param("ruleId") Long ruleId,
            @Param("sequenceKey") String sequenceKey, @Param("periodKey") String periodKey,
            @Param("startValue") Long startValue, @Param("step") Integer step);

    /**
     * 抬升流水下界：行不存在时以 minimumValue 插入，存在时取当前值与 minimumValue 的较大者。
     * 用于存量单号高于序列时的自愈，不会降低已分配流水。
     */
    int raiseToAtLeast(@Param("id") Long id, @Param("ruleId") Long ruleId,
            @Param("sequenceKey") String sequenceKey, @Param("periodKey") String periodKey,
            @Param("minimumValue") Long minimumValue);

    /**
     * 锁定读取当前流水行（本事务已分配后回读本次值；行锁持有到事务提交）
     */
    SysNumberSequence selectForUpdate(@Param("ruleId") Long ruleId,
            @Param("sequenceKey") String sequenceKey, @Param("periodKey") String periodKey);

    /**
     * 只读查询当前流水行（预览用，不锁行、不递增）
     */
    SysNumberSequence selectByKey(@Param("ruleId") Long ruleId,
            @Param("sequenceKey") String sequenceKey, @Param("periodKey") String periodKey);
}
