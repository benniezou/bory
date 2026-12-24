package com.bory.dataproc.outbound.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.dataproc.outbound.domain.ApiOutboundAttempt;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 外呼尝试历史 Mapper（只追加 + 按任务批量清理）。
 *
 * @author bory
 */
public interface ApiOutboundAttemptMapper extends BaseMapper<ApiOutboundAttempt>
{
    /**
     * 归档：把选中的任务行整行搬进历史表。
     *
     * <p>用 {@code INSERT ... SELECT} 而不是「读出来再写回去」：后者在两千万行的
     * 清理任务里会把数据在应用侧过一遍，既慢又把 MEDIUMTEXT 拉进 JVM。
     * 列序必须与主表完全一致，DDL 与历史表是同一段定义（{@code CREATE TABLE ... LIKE}），
     * 改主表列必须同步改这里 —— 这条约束由 {@code OutboundDdlContractTest} 逐列比对守住。
     *
     * <p>{@code NOT EXISTS} 不是多余的：归档与删除是两条语句，中间进程被 kill 就会留下
     * 「历史表有、主表也有」的行。没有这层保护，下一次清理会在同一个 task_id 上撞主键，
     * 整批回滚，积压永远清不掉（表现为 nightly job 天天报错但没人看日志）。
     */
    @Insert("<script>"
            + "INSERT INTO api_outbound_task_history "
            + "SELECT * FROM api_outbound_task t WHERE t.task_id IN ("
            + "<foreach collection='taskIds' item='id' open='' separator=',' close=''>#{id}</foreach>"
            + ") AND NOT EXISTS (SELECT 1 FROM api_outbound_task_history h WHERE h.task_id = t.task_id)"
            + "</script>")
    int archiveTasks(@Param("taskIds") List<Long> taskIds);
}
