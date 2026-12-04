package com.bory.outsource.mapper;

import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.outsource.domain.InvOutsideStock;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 外协仓批次库存余额表 Mapper，对应数据库表 inv_outside_stock。
 * <p>自定义 SQL 只承载行锁 / 幂等 / 单表聚合；其余查询走 BaseMapper + LambdaQueryWrapper。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
@Mapper
public interface InvOutsideStockMapper extends BaseMapper<InvOutsideStock>
{
    /**
     * 按业务唯一键锁定余额行（location_site_id 由服务层归一，0=不限库位）。
     */
    @Select("SELECT * FROM inv_outside_stock WHERE warehouse_site_id=#{warehouseSiteId} AND supplier_id=#{supplierId} "
          + "AND material_id=#{materialId} AND lot_no=#{lotNo} AND location_site_id=#{locationSiteId} FOR UPDATE")
    InvOutsideStock selectByKeyForUpdate(@Param("warehouseSiteId") Long warehouseSiteId, @Param("supplierId") Long supplierId,
            @Param("materialId") Long materialId, @Param("lotNo") String lotNo, @Param("locationSiteId") Long locationSiteId);

    /**
     * 按 FIFO 锁定有余额的行，用于未指定批次的扣减。
     */
    @Select("SELECT * FROM inv_outside_stock WHERE warehouse_site_id=#{warehouseSiteId} AND supplier_id=#{supplierId} "
          + "AND material_id=#{materialId} AND qty > 0 ORDER BY inbound_time ASC, id ASC FOR UPDATE")
    List<InvOutsideStock> selectFifoForUpdate(@Param("warehouseSiteId") Long warehouseSiteId,
            @Param("supplierId") Long supplierId, @Param("materialId") Long materialId);

    /**
     * 按批次锁定有余额的行，用于指定批次扣减。
     */
    @Select("SELECT * FROM inv_outside_stock WHERE warehouse_site_id=#{warehouseSiteId} AND supplier_id=#{supplierId} "
          + "AND material_id=#{materialId} AND lot_no=#{lotNo} AND qty > 0 ORDER BY inbound_time ASC, id ASC FOR UPDATE")
    List<InvOutsideStock> selectByLotForUpdate(@Param("warehouseSiteId") Long warehouseSiteId,
            @Param("supplierId") Long supplierId, @Param("materialId") Long materialId, @Param("lotNo") String lotNo);
}
