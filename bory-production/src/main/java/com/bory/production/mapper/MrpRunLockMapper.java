package com.bory.production.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * MRP 全局运算闸门 Mapper（mrp_run_lock 固定单行，id 恒为 1）
 * <p>
 * 抢锁用 select ... for update：行锁随事务提交/回滚释放，天然覆盖
 * 「检查是否有 RUNNING 批次 → 占计划 CAS → 插批次 → 写持有者」整个临界区，
 * 取代原先 count 检查与插入之间的竞态窗口。
 * </p>
 *
 * @author bory
 * @date 2026-12-04
 */
@Mapper
public interface MrpRunLockMapper
{
    /**
     * 锁定闸门单行并返回当前持有批次ID（NULL 表示空闲）。
     */
    @Select("select holder_run_id from mrp_run_lock where id = 1 for update")
    Long selectHolderForUpdate();

    /**
     * 写入持有者（抢锁事务内调用，随事务提交生效）。
     *
     * @return 影响行数；0 表示单行种子缺失，需执行 20261204 迁移
     */
    @Update("update mrp_run_lock set holder_run_id = #{runId}, holder_plan_id = #{planId}, "
            + "acquired_time = now(), update_time = now() where id = 1")
    int hold(@Param("runId") Long runId, @Param("planId") Long planId);

    /**
     * 释放闸门；带 holder_run_id 条件，旧批次收尾不会清掉新批次的持有。
     */
    @Update("update mrp_run_lock set holder_run_id = null, holder_plan_id = null, "
            + "acquired_time = null, update_time = now() where id = 1 and holder_run_id = #{runId}")
    int release(@Param("runId") Long runId);
}
