package com.bory.sales.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.sales.domain.SalesOrder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 销售订单主档 Mapper
 *
 * @author bory
 * @date 2026-11-30
 */
@Mapper
public interface SalesOrderMapper extends BaseMapper<SalesOrder>
{
    /**
     * 行锁读取订单：审核/作废/发货先锁单，防止并发重复预占与超发。
     */
    @Select("SELECT * FROM sales_order WHERE id = #{id} AND del_flag = '0' FOR UPDATE")
    SalesOrder selectByIdForUpdate(@Param("id") Long id);
}
