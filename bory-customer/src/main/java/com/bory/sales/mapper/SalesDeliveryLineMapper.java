package com.bory.sales.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.sales.domain.SalesDeliveryLine;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 销售发货单明细 Mapper
 *
 * @author bory
 * @date 2026-11-30
 */
@Mapper
public interface SalesDeliveryLineMapper extends BaseMapper<SalesDeliveryLine>
{
    /**
     * 物理删除发货明细：改量重建时唯一键 uk(delivery_id, line_no) 不含 del_flag，
     * 软删会残留旧行占键，必须物理删除。
     */
    @Delete("delete from sales_delivery_line where delivery_id = #{deliveryId}")
    int deleteByDeliveryIdPhysical(@Param("deliveryId") Long deliveryId);
}
