package com.bory.sales.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.sales.domain.SalesOrderLine;
import org.apache.ibatis.annotations.Mapper;

/**
 * 销售订单明细 Mapper
 *
 * @author bory
 * @date 2026-11-30
 */
@Mapper
public interface SalesOrderLineMapper extends BaseMapper<SalesOrderLine>
{
}
