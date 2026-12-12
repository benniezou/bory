package com.bory.inventory.mapper;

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
               AND event_type IN ('QUALITY_HOLD', 'QUALITY_RELEASE')
               AND (
                     (publish_status IN ('PENDING', 'FAILED')
                      AND retry_count < #{maxRetry}
                      AND (next_retry_at IS NULL OR next_retry_at <= NOW()))
                  OR (publish_status = 'PROCESSING' AND updated_at < #{staleBefore})
                   )
             ORDER BY id
             LIMIT #{limit}
            """)
    List<QmsOutboxEvent> selectConsumable(@Param("maxRetry") int maxRetry,
            @Param("staleBefore") Date staleBefore, @Param("limit") int limit);

    @Update("""
            UPDATE qm_integration_outbox
               SET publish_status = 'PROCESSING', updated_at = NOW()
             WHERE id = #{id}
               AND (publish_status IN ('PENDING', 'FAILED')
                    OR (publish_status = 'PROCESSING' AND updated_at < #{staleBefore}))
            """)
    int claim(@Param("id") Long id, @Param("staleBefore") Date staleBefore);

    @Update("""
            UPDATE qm_integration_outbox
               SET publish_status = 'SUCCESS', published_at = NOW(), last_error = NULL, updated_at = NOW()
             WHERE id = #{id}
            """)
    int markSuccess(@Param("id") Long id);

    @Update("""
            UPDATE qm_integration_outbox
               SET publish_status = 'FAILED', retry_count = retry_count + 1,
                   last_error = #{error}, next_retry_at = #{nextRetryAt}, updated_at = NOW()
             WHERE id = #{id}
            """)
    int markFailed(@Param("id") Long id, @Param("error") String error,
            @Param("nextRetryAt") Date nextRetryAt);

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
     * 冻结动作的原始库存状态：HOLD 入账时源行出库流水的 stock_status。
     * 释放必须转回该状态，不能无条件回 AVAILABLE，否则待检库存会被直接放成可用库存。
     */
    @Select("""
            SELECT DISTINCT stock_status
              FROM inv_transaction
             WHERE doc_type = 'QC_INSP_LOT'
               AND doc_id = #{holdId}
               AND direction = 'OUT'
               AND stock_status IN ('AVAILABLE', 'IQC_PENDING')
             LIMIT 1
            """)
    String selectHoldSourceStatus(@Param("holdId") Long holdId);
}
