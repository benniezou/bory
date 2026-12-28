package com.bory.sales.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.sales.domain.SalesDelivery;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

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
    SalesDelivery selectByIdForUpdate(@Param("id") Long id);

    /**
     * 数据库条件更新红冲：仅当发货单仍为已出库且版本一致时置为已红冲，返回受影响行数。
     */
    int markReversedIfPosted(@Param("id") Long id, @Param("expectedVersion") String expectedVersion,
            @Param("operator") String operator);
}
