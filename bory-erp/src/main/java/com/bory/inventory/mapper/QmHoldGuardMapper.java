package com.bory.inventory.mapper;

import java.math.BigDecimal;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 质量冻结防御查询（ERP 库存侧）
 * <p>
 * 事件消费有延迟或失败时，预占/出库仍须按活动冻结单直接拦截，
 * 避免仅依赖发件箱同步结果。QC 状态搬运出 HOLD 前另须核验
 * QUALITY_RELEASE 事件背书与冻结单核销量口径（BORY-12-0190）。
 * </p>
 *
 * @author bory
 * @date 2026-12-12
 */
@Mapper
public interface QmHoldGuardMapper
{
    @Select("""
            SELECT hold_no
              FROM qm_quality_hold
             WHERE hold_status IN ('HELD', 'PARTIAL_RELEASE')
               AND hold_qty > released_qty
               AND material_id = #{materialId}
               AND (batch_no IS NULL OR batch_no = ''
                    OR (#{batchNo} IS NOT NULL AND #{batchNo} <> '' AND batch_no = #{batchNo}))
               AND (warehouse_id IS NULL OR warehouse_id = #{warehouseSiteId})
               AND (location_id IS NULL OR location_id = #{locationSiteId})
             ORDER BY id
             LIMIT 5
            """)
    List<String> selectActiveHoldNos(@Param("materialId") Long materialId,
            @Param("batchNo") String batchNo,
            @Param("warehouseSiteId") Long warehouseSiteId,
            @Param("locationSiteId") Long locationSiteId);

    /**
     * HOLD 搬运的事件背书（BORY-12-0190）：事件 id 必须是该冻结单（aggregate_id=holdId，
     * 且 qm_quality_hold 按 id+hold_no 双条件对得上号）面向 ERP 发出的 QUALITY_RELEASE 事件。
     * 计数为 0 即搬运无释放单据依据，一律拒绝。
     */
    @Select("""
            SELECT COUNT(1)
              FROM qm_integration_outbox o
             WHERE o.id = #{eventId}
               AND o.target_system = 'ERP'
               AND o.event_type = 'QUALITY_RELEASE'
               AND o.aggregate_id = #{holdId}
               AND EXISTS (SELECT 1 FROM qm_quality_hold h
                            WHERE h.id = o.aggregate_id AND h.hold_no = #{holdNo})
            """)
    long countReleaseEventBacked(@Param("holdId") Long holdId, @Param("holdNo") String holdNo,
            @Param("eventId") Long eventId);

    /**
     * 冻结单的核准搬出量口径（BORY-12-0190）：释放/取消终态（RELEASED/CANCELLED）
     * 视同整单核准（hold_qty）；仍在流程中（HELD/PARTIAL_RELEASE）只认已核准释放量
     * （released_qty）。查无单据返回 null。
     */
    @Select("""
            SELECT CASE WHEN h.hold_status IN ('RELEASED', 'CANCELLED')
                        THEN COALESCE(h.hold_qty, 0)
                        ELSE COALESCE(h.released_qty, 0)
                   END
              FROM qm_quality_hold h
             WHERE h.id = #{holdId}
               AND h.hold_no = #{holdNo}
            """)
    BigDecimal selectReleaseAuthorizedQty(@Param("holdId") Long holdId, @Param("holdNo") String holdNo);

    /**
     * 该冻结单号累计已搬运的 HOLD 出量（inv_transaction 台账，QC 搬运 OUT 腿）：
     * 本次搬运加历史搬运合计不得超过 {@link #selectReleaseAuthorizedQty} 的核准口径。
     */
    @Select("""
            SELECT COALESCE(SUM(change_qty), 0)
              FROM inv_transaction
             WHERE doc_type = 'QC_INSP_LOT'
               AND doc_no = #{holdNo}
               AND direction = 'OUT'
               AND stock_status = 'HOLD'
            """)
    BigDecimal sumAppliedHoldReleaseQty(@Param("holdNo") String holdNo);
}
