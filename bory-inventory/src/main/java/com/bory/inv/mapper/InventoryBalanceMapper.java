package com.bory.inv.mapper;

import java.math.BigDecimal;
import java.util.Map;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.inv.domain.InventoryBalance;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 即时库存余额 Mapper
 * <p>
 * 过账写路径必须走 selectForUpdate 行锁：MP 未启用乐观锁拦截器，并发提交靠
 * SELECT ... FOR UPDATE 串行化同一余额行，避免超扣或覆盖。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
@Mapper
public interface InventoryBalanceMapper extends BaseMapper<InventoryBalance>
{
    /**
     * 按六维锁定余额行；不存在时返回 null（调用方新建并 insert）。
     */
    @Select("""
            SELECT * FROM inv_balance
            WHERE material_id = #{materialId}
              AND warehouse_site_id = #{warehouseSiteId}
              AND zone_site_id = #{zoneSiteId}
              AND location_site_id = #{locationSiteId}
              AND lot_no = #{lotNo}
              AND stock_status = #{stockStatus}
            FOR UPDATE
            """)
    InventoryBalance selectForUpdate(@Param("materialId") Long materialId,
                                     @Param("warehouseSiteId") Long warehouseSiteId,
                                     @Param("zoneSiteId") Long zoneSiteId,
                                     @Param("locationSiteId") Long locationSiteId,
                                     @Param("lotNo") String lotNo,
                                     @Param("stockStatus") String stockStatus);

    /**
     * 按余额ID锁定行（出库/调拨/盘亏/冲销按余额行定位时使用）。
     */
    @Select("SELECT * FROM inv_balance WHERE id = #{id} FOR UPDATE")
    InventoryBalance selectByIdForUpdate(@Param("id") Long id);

    /**
     * 工作台汇总：SKU 数、在库/可用总量与四种异常状态数量。
     */
    @Select("""
            SELECT
              COUNT(DISTINCT CASE WHEN on_hand_qty > 0 THEN material_id END) AS skuCount,
              COALESCE(SUM(on_hand_qty), 0) AS totalOnHandQty,
              COALESCE(SUM(CASE WHEN stock_status = 'AVAILABLE' THEN available_qty ELSE 0 END), 0) AS availableQty,
              COALESCE(SUM(CASE WHEN stock_status = 'IQC_PENDING' THEN on_hand_qty ELSE 0 END), 0) AS iqcPendingQty,
              COALESCE(SUM(CASE WHEN stock_status = 'REJECTED' THEN on_hand_qty ELSE 0 END), 0) AS rejectedQty,
              COALESCE(SUM(CASE WHEN stock_status = 'HOLD' THEN on_hand_qty ELSE 0 END), 0) AS holdQty,
              COALESCE(SUM(CASE WHEN stock_status = 'SCRAP' THEN on_hand_qty ELSE 0 END), 0) AS scrapQty
            FROM inv_balance
            """)
    Map<String, Object> selectDashboardMetrics();

    /**
     * 某物料在指定仓库范围内的可用库存合计（后续出库/可用量校验复用）。
     */
    @Select("""
            SELECT COALESCE(SUM(available_qty), 0) FROM inv_balance
            WHERE material_id = #{materialId}
              AND stock_status = 'AVAILABLE'
              AND (#{warehouseSiteId} IS NULL OR warehouse_site_id = #{warehouseSiteId})
            """)
    BigDecimal sumAvailableByMaterial(@Param("materialId") Long materialId,
                                      @Param("warehouseSiteId") Long warehouseSiteId);
}
