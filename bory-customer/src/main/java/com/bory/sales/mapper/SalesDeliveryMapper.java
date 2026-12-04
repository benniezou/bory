package com.bory.sales.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.sales.domain.SalesDelivery;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 销售发货单主档 Mapper
 *
 * @author bory
 * @date 2026-11-30
 */
@Mapper
public interface SalesDeliveryMapper extends BaseMapper<SalesDelivery>
{
    /**
     * 行锁读取发货单：过账/作废先锁单，防止并发重复出库。
     */
    @Select("SELECT * FROM sales_delivery WHERE id = #{id} AND del_flag = '0' FOR UPDATE")
    SalesDelivery selectByIdForUpdate(@Param("id") Long id);
}
