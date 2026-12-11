package com.bory.inventory.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 质量冻结防御查询（ERP 库存侧）
 * <p>
 * 事件消费有延迟或失败时，预占/出库仍须按活动冻结单直接拦截，
 * 避免仅依赖发件箱同步结果。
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
}
