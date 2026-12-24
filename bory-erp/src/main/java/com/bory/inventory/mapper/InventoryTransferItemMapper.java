package com.bory.inventory.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.inventory.domain.InventoryTransferItem;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 库存调拨单明细 Mapper
 *
 * @author bory
 * @date 2026-11-30
 */
@Mapper
public interface InventoryTransferItemMapper extends BaseMapper<InventoryTransferItem>
{
    /**
     * 物理删除某调拨单的全部明细行，用于草稿整单替换。
     */
    int deleteByTransferId(@Param("transferId") Long transferId);
}
