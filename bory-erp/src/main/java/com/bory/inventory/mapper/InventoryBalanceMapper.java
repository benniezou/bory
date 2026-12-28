package com.bory.inventory.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.inventory.domain.InventoryBalance;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;
import java.util.Map;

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
    InventoryBalance selectForUpdate(@Param("materialId") Long materialId,
                                     @Param("warehouseSiteId") Long warehouseSiteId,
                                     @Param("zoneSiteId") Long zoneSiteId,
                                     @Param("locationSiteId") Long locationSiteId,
                                     @Param("lotNo") String lotNo,
                                     @Param("stockStatus") String stockStatus);

    /**
     * 按余额ID锁定行（出库/调拨/盘亏/冲销按余额行定位时使用）。
     */
    InventoryBalance selectByIdForUpdate(@Param("id") Long id);

    /**
     * 按版本号原子抢占余额行（红冲写台账前执行），返回 0 表示版本已变化。
     */
    int claimBalanceVersion(@Param("id") Long id,
                            @Param("expectedVersion") Integer expectedVersion);

    /**
     * 工作台汇总：SKU 数、在库/可用总量与四种异常状态数量。
     */
    Map<String, Object> selectDashboardMetrics();

    /**
     * 某物料在指定仓库范围内的可用库存合计（后续出库/可用量校验复用）。
     */
    BigDecimal sumAvailableByMaterial(@Param("materialId") Long materialId,
                                      @Param("warehouseSiteId") Long warehouseSiteId);
}
