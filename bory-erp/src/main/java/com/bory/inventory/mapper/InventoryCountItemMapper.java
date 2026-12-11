package com.bory.inventory.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.inventory.domain.InventoryCountItem;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 库存盘点单明细 Mapper
 *
 * @author bory
 * @date 2026-11-30
 */
@Mapper
public interface InventoryCountItemMapper extends BaseMapper<InventoryCountItem>
{
    /**
     * 物理删除某盘点单的全部明细行，用于草稿重新快照。
     */
    int deleteByCountId(@Param("countId") Long countId);
}
