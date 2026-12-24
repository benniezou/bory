package com.bory.inventory.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.inventory.domain.InventoryCountItem;
import org.apache.ibatis.annotations.Mapper;

/**
 * 库存盘点单明细 Mapper
 *
 * @author bory
 * @date 2026-11-30
 */
@Mapper
public interface InventoryCountItemMapper extends BaseMapper<InventoryCountItem>
{
}
