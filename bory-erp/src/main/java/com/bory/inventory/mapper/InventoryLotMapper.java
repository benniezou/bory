package com.bory.inventory.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.inventory.domain.InventoryLot;
import org.apache.ibatis.annotations.Mapper;

/**
 * 库存批次档案 Mapper
 *
 * @author bory
 * @date 2026-11-30
 */
@Mapper
public interface InventoryLotMapper extends BaseMapper<InventoryLot>
{
}
