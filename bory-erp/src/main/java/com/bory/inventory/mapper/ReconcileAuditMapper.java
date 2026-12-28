package com.bory.inventory.mapper;

import java.time.LocalDate;
import java.time.LocalDateTime;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import com.bory.inventory.domain.ReconcileAudit;

/**
 * 对账审计表 Mapper：唯一键 (reconcile_date, window_type) 约束同日同窗口单条记录。
 *
 * @author bory
 */
@Mapper
public interface ReconcileAuditMapper
{
    @Select("""
            SELECT COUNT(1)
              FROM erp_reconcile_audit
             WHERE reconcile_date = #{reconcileDate}
               AND window_type = #{windowType}
               AND status = 'SUCCESS'
            """)
    int countSuccess(@Param("reconcileDate") LocalDate reconcileDate, @Param("windowType") String windowType);

    @Select("""
            SELECT id, reconcile_date, window_type, window_start, window_end, status,
                   batch_id, diff_count, matched, report_json, error_message,
                   started_at, finished_at, create_time, update_time
              FROM erp_reconcile_audit
             WHERE reconcile_date = #{reconcileDate}
               AND window_type = #{windowType}
            """)
    ReconcileAudit selectByDateAndType(@Param("reconcileDate") LocalDate reconcileDate,
            @Param("windowType") String windowType);

    @Select("""
            SELECT id, reconcile_date, window_type, window_start, window_end, status,
                   batch_id, diff_count, matched, report_json, error_message,
                   started_at, finished_at, create_time, update_time
              FROM erp_reconcile_audit
             WHERE window_type = #{windowType}
             ORDER BY reconcile_date DESC, id DESC
             LIMIT 1
            """)
    ReconcileAudit selectLatest(@Param("windowType") String windowType);

    @Insert("""
            INSERT INTO erp_reconcile_audit (
                id, reconcile_date, window_type, window_start, window_end, status,
                batch_id, diff_count, matched, report_json, error_message,
                started_at, finished_at, create_time, update_time
            ) VALUES (
                #{id}, #{reconcileDate}, #{windowType}, #{windowStart}, #{windowEnd}, #{status},
                #{batchId,jdbcType=VARCHAR}, #{diffCount,jdbcType=INTEGER}, #{matched,jdbcType=TINYINT},
                #{reportJson,jdbcType=VARCHAR}, #{errorMessage,jdbcType=VARCHAR},
                #{startedAt}, #{finishedAt,jdbcType=TIMESTAMP}, #{createTime}, #{updateTime}
            )
            """)
    int insert(ReconcileAudit audit);

    @Update("""
            UPDATE erp_reconcile_audit
               SET status = 'RUNNING',
                   window_start = #{windowStart},
                   window_end = #{windowEnd},
                   started_at = #{startedAt},
                   finished_at = NULL,
                   error_message = NULL,
                   batch_id = NULL,
                   diff_count = NULL,
                   matched = NULL,
                   report_json = NULL,
                   update_time = #{startedAt}
             WHERE id = #{id}
               AND status = 'FAILED'
            """)
    int restartFailed(@Param("id") Long id, @Param("windowStart") LocalDateTime windowStart,
            @Param("windowEnd") LocalDateTime windowEnd, @Param("startedAt") LocalDateTime startedAt);

    @Update("""
            UPDATE erp_reconcile_audit
               SET status = 'SUCCESS',
                   batch_id = #{batchId},
                   diff_count = #{diffCount},
                   matched = #{matched},
                   report_json = #{reportJson,jdbcType=VARCHAR},
                   error_message = NULL,
                   finished_at = #{finishedAt},
                   update_time = #{finishedAt}
             WHERE reconcile_date = #{reconcileDate}
               AND window_type = #{windowType}
               AND status = 'RUNNING'
            """)
    int markSuccess(@Param("reconcileDate") LocalDate reconcileDate, @Param("windowType") String windowType,
            @Param("batchId") String batchId, @Param("diffCount") int diffCount,
            @Param("matched") boolean matched, @Param("reportJson") String reportJson,
            @Param("finishedAt") LocalDateTime finishedAt);

    @Update("""
            UPDATE erp_reconcile_audit
               SET status = 'PARTIAL_FAILED',
                   batch_id = #{batchId},
                   diff_count = #{diffCount},
                   matched = #{matched},
                   report_json = #{reportJson,jdbcType=VARCHAR},
                   error_message = #{errorMessage,jdbcType=VARCHAR},
                   finished_at = #{finishedAt},
                   update_time = #{finishedAt}
             WHERE reconcile_date = #{reconcileDate}
               AND window_type = #{windowType}
               AND status = 'RUNNING'
            """)
    int markPartialFailed(@Param("reconcileDate") LocalDate reconcileDate, @Param("windowType") String windowType,
            @Param("batchId") String batchId, @Param("diffCount") int diffCount,
            @Param("matched") boolean matched, @Param("reportJson") String reportJson,
            @Param("errorMessage") String errorMessage, @Param("finishedAt") LocalDateTime finishedAt);

    @Update("""
            UPDATE erp_reconcile_audit
               SET status = 'FAILED',
                   error_message = #{errorMessage,jdbcType=VARCHAR},
                   finished_at = #{finishedAt},
                   update_time = #{finishedAt}
             WHERE reconcile_date = #{reconcileDate}
               AND window_type = #{windowType}
               AND status = 'RUNNING'
            """)
    int markFailed(@Param("reconcileDate") LocalDate reconcileDate, @Param("windowType") String windowType,
            @Param("errorMessage") String errorMessage, @Param("finishedAt") LocalDateTime finishedAt);
}
