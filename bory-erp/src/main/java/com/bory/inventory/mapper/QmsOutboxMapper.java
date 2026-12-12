package com.bory.inventory.mapper;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

import com.bory.inventory.domain.QmsOutboxEvent;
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
public interface QmsOutboxMapper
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
    List<QmsOutboxEvent> selectConsumable(@Param("maxRetry") int maxRetry,
            @Param("staleBefore") Date staleBefore, @Param("limit") int limit);

    @Update("""
            UPDATE qm_integration_outbox
               SET publish_status = 'PROCESSING', updated_at = sysdate()
             WHERE id = #{id}
               AND (publish_status IN ('PENDING', 'FAILED')
                    OR (publish_status = 'PROCESSING' AND updated_at < #{staleBefore}))
            """)
    int claim(@Param("id") Long id, @Param("staleBefore") Date staleBefore);

    @Update("""
            UPDATE qm_integration_outbox
               SET publish_status = 'SUCCESS', published_at = sysdate(), last_error = NULL, updated_at = sysdate()
             WHERE id = #{id}
            """)
    int markSuccess(@Param("id") Long id);

    @Update("""
            UPDATE qm_integration_outbox
               SET publish_status = 'FAILED', retry_count = retry_count + 1,
                   last_error = #{error}, next_retry_at = #{nextRetryAt}, updated_at = sysdate()
             WHERE id = #{id}
            """)
    int markFailed(@Param("id") Long id, @Param("error") String error,
            @Param("nextRetryAt") Date nextRetryAt);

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
    List<QmsOutboxEvent> selectSuccessByHoldId(@Param("holdId") Long holdId);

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
