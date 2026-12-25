package com.bory.system.mapper;

import org.apache.ibatis.annotations.Param;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.system.domain.CodeSequence;

/**
 * 业务编码流水 数据层
 * <p>
 * 三条语句构成发号三件套（文档 §6.5），必须被同一个 Spring 事务、同一数据源连接执行：
 * {@code insertOrLockSequence} 初始化当期流水并直接取排他锁 → {@code selectSequenceForUpdate} 读锁行 →
 * {@code updateSequenceValue} 递增回写。锁在事务外等于没锁（语句一结束锁就还回去了）。
 *
 * @author bory
 */
public interface CodeSequenceMapper extends BaseMapper<CodeSequence>
{
    /**
     * 初始化当期流水行并直接取得排他锁
     * <p>
     * 靠 uk_rule_period 去重：并发首次初始化时只有一个事务插入成功，其余走 ON DUPLICATE KEY UPDATE
     * 等待唯一键记录排他锁，而非以共享锁命中后再升级；已有流水行无操作，不改 current_value 与 update_time。
     *
     * @param id        流水主键
     * @param ruleCode  规则标识
     * @param periodKey 周期键
     * @return 影响行数（插入 1 / 已有行无操作 0）
     */
    public int insertOrLockSequence(@Param("id") Long id, @Param("ruleCode") String ruleCode,
            @Param("periodKey") String periodKey);

    /**
     * 锁定并读取当期流水行
     * <p>
     * 锁粒度：一行（同一 rule_code + period_key 的并发请求在这里串行化，其他规则/其他周期互不阻塞）。
     *
     * @param ruleCode  规则标识
     * @param periodKey 周期键
     * @return 流水行
     */
    public CodeSequence selectSequenceForUpdate(@Param("ruleCode") String ruleCode, @Param("periodKey") String periodKey);

    /**
     * 回写当期流水
     *
     * @param id        流水主键（上一步锁到的那一行）
     * @param nextValue 已发出的最新号
     * @return 影响行数
     */
    public int updateSequenceValue(@Param("id") Long id, @Param("nextValue") Long nextValue);

    /**
     * 把当期流水抬到不低于 minimumValue（取号守卫，N-215）
     * <p>
     * 与发号三件套不同：本方法不占号，所以不需要先锁行再回写，一条 upsert + GREATEST 即原子完成，
     * 并发下两个调用方各自抬升也不会把流水降回去。
     *
     * @param id           新建流水行的主键（行已存在时不使用）
     * @param ruleCode     规则标识
     * @param periodKey    周期键
     * @param minimumValue 业务表当前周期内已占用的最大流水
     * @return 影响行数（插入 1 / 更新 1 / 无变化 0）
     */
    public int raiseSequenceToAtLeast(@Param("id") Long id, @Param("ruleCode") String ruleCode,
            @Param("periodKey") String periodKey, @Param("minimumValue") long minimumValue);
}
