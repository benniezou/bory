package com.bory.system.mapper;

import org.apache.ibatis.annotations.Param;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.system.domain.SysCodeSequence;

/**
 * 业务编码流水 数据层
 * <p>
 * 三条语句构成发号三件套（文档 §6.5），必须被同一个 Spring 事务、同一数据源连接执行：
 * {@code insertIgnoreSequence} 初始化当期流水 → {@code selectSequenceForUpdate} 锁行取号 →
 * {@code updateSequenceValue} 递增回写。锁在事务外等于没锁（语句一结束锁就还回去了）。
 *
 * @author bory
 */
public interface SysCodeSequenceMapper extends BaseMapper<SysCodeSequence>
{
    /**
     * 初始化当期流水行
     * <p>
     * id 由应用侧雪花生成（本表不是 auto_increment），靠 uk_rule_period 去重：
     * 并发首次初始化时只有一个事务插入成功，其余返回 0 行而不抛重复键异常。
     *
     * @param id       流水主键
     * @param ruleCode 规则标识
     * @param periodKey 周期键
     * @return 影响行数（0 表示该行已被别的事务建好）
     */
    public int insertIgnoreSequence(@Param("id") Long id, @Param("ruleCode") String ruleCode,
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
    public SysCodeSequence selectSequenceForUpdate(@Param("ruleCode") String ruleCode, @Param("periodKey") String periodKey);

    /**
     * 回写当期流水
     *
     * @param id        流水主键（上一步锁到的那一行）
     * @param nextValue 已发出的最新号
     * @return 影响行数
     */
    public int updateSequenceValue(@Param("id") Long id, @Param("nextValue") Long nextValue);
}
