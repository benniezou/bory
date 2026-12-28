package com.bory.inventory.mapper;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

import com.bory.inventory.domain.OutboxEvent;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * QMS 发件箱消费 Mapper（ERP 侧）
 * <p>
 * 直接读取 qm_integration_outbox，避免 erp 模块编译期依赖 qms；
 * 领取用条件 UPDATE 保证多实例只消费一次，PROCESSING 超时可回收重试。
 * </p>
 *
 * @author bory
 * @date 2026-12-12
 */
@Mapper
public interface OutboxMapper
{
    @Select("""
            SELECT id, event_key AS eventKey, event_type AS eventType, aggregate_id AS aggregateId,
                   payload_json AS payloadJson, publish_status AS publishStatus, retry_count AS retryCount
              FROM qm_integration_outbox
             WHERE target_system = 'ERP'
               AND event_type IN ('QUALITY_HOLD', 'QUALITY_RELEASE', 'INSPECTION_RESULT', 'NCR_CLOSED')
               AND (
                     (publish_status IN ('PENDING', 'FAILED')
                      AND retry_count < #{maxRetry}
                      AND (next_retry_at IS NULL OR next_retry_at <= sysdate()))
                  OR (publish_status = 'PROCESSING' AND updated_at < #{staleBefore})
                   )
             ORDER BY id
             LIMIT #{limit}
            """)
    List<OutboxEvent> selectConsumable(@Param("maxRetry") int maxRetry,
            @Param("staleBefore") Date staleBefore, @Param("limit") int limit);

    @Update("""
            UPDATE qm_integration_outbox
               SET publish_status = 'PROCESSING', updated_at = sysdate()
             WHERE id = #{id}
               AND retry_count < #{maxRetry}
               AND (publish_status IN ('PENDING', 'FAILED')
                    OR (publish_status = 'PROCESSING' AND updated_at < #{staleBefore}))
            """)
    int claim(@Param("id") Long id, @Param("staleBefore") Date staleBefore,
            @Param("maxRetry") int maxRetry);

    /**
     * 成功回写带 {@code publish_status='PROCESSING'} 前提：领取后卡死超过 stale 窗口的行会被
     * 别的实例重新领取，无前提的覆盖会把新持有者的在途状态改成 SUCCESS。0 行即租约已失。
     */
    @Update("""
            UPDATE qm_integration_outbox
               SET publish_status = 'SUCCESS', published_at = sysdate(), last_error = NULL, updated_at = sysdate()
             WHERE id = #{id}
               AND publish_status = 'PROCESSING'
            """)
    int markSuccess(@Param("id") Long id);

    /**
     * 失败回写：自增后触顶的事件转 DEAD 终态并清空下次重试时间，未触顶保持 FAILED 退避重试。
     * 判定与自增在同一条 UPDATE 里读数据库当前值，避免 Java 侧读到过期计数后误判；
     * {@code retry_count} 自增必须排在最后——MySQL 单表 UPDATE 的 SET 从左到右取已更新的值。
     * {@code publish_status='PROCESSING'} 是同一条语句的租约 fencing：租约易手后不许把
     * 新持有者的行写成 FAILED，那会让已搬运的事件重新进入重试队列。
     */
    @Update("""
            UPDATE qm_integration_outbox
               SET publish_status = CASE WHEN retry_count + 1 >= #{maxRetry} THEN 'DEAD' ELSE 'FAILED' END,
                   next_retry_at = CASE WHEN retry_count + 1 >= #{maxRetry} THEN NULL ELSE #{nextRetryAt,jdbcType=TIMESTAMP} END,
                   last_error = #{error},
                   updated_at = sysdate(),
                   retry_count = retry_count + 1
             WHERE id = #{id}
               AND publish_status = 'PROCESSING'
            """)
    int markFailed(@Param("id") Long id, @Param("error") String error,
            @Param("nextRetryAt") Date nextRetryAt, @Param("maxRetry") int maxRetry);

    /**
     * 同一冻结单已成功消费的 HOLD/RELEASE 事件（释放量守卫专用）。
     * 有意仅认 QUALITY_HOLD/QUALITY_RELEASE：INSPECTION_RESULT/NCR_CLOSED 的 aggregate_id
     * 属检验单/不合格单口径，混入会污染“已冻结量”对账。
     */
    @Select("""
            SELECT id, event_key AS eventKey, event_type AS eventType, aggregate_id AS aggregateId,
                   payload_json AS payloadJson, publish_status AS publishStatus, retry_count AS retryCount
              FROM qm_integration_outbox
             WHERE target_system = 'ERP'
               AND event_type IN ('QUALITY_HOLD', 'QUALITY_RELEASE')
               AND aggregate_id = #{holdId}
               AND publish_status = 'SUCCESS'
             ORDER BY id
            """)
    List<OutboxEvent> selectSuccessByHoldId(@Param("holdId") Long holdId);

    @Select("""
            SELECT COUNT(*)
              FROM inv_transaction
             WHERE doc_type = 'QC_INSP_LOT'
               AND doc_id = #{holdId}
               AND idempotent_key LIKE CONCAT('QC_INSP:', #{holdNo}, ':', #{eventId}, ':%')
            """)
    long countAppliedTransition(@Param("holdId") Long holdId, @Param("holdNo") String holdNo,
            @Param("eventId") String eventId);

    /**
     * NCR 已完成处置的方式清单（NCR_CLOSED payload 不携带处置方式，直查 QMS 表补齐契约）。
     * decision_status=COMPLETED 是 NCR 可关闭的前置（未完成处置不允许关闭）。
     */
    @Select("""
            SELECT DISTINCT disposition_type
              FROM qm_nonconformance_disposition
             WHERE ncr_id = #{ncrId}
               AND decision_status = 'COMPLETED'
             ORDER BY disposition_type
            """)
    List<String> selectCompletedDispositionTypes(@Param("ncrId") Long ncrId);

    /** NCR 已完成 SCRAP 处置的数量合计（无记录返回 0） */
    @Select("""
            SELECT COALESCE(SUM(disposition_qty), 0)
              FROM qm_nonconformance_disposition
             WHERE ncr_id = #{ncrId}
               AND decision_status = 'COMPLETED'
               AND disposition_type = 'SCRAP'
            """)
    BigDecimal selectCompletedScrapQty(@Param("ncrId") Long ncrId);
}
