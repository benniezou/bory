package com.bory.inventory.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.inventory.domain.InventoryTransfer;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 库存调拨单主档 Mapper
 *
 * @author bory
 * @date 2026-11-30
 */
@Mapper
public interface InventoryTransferMapper extends BaseMapper<InventoryTransfer>
{
    /**
     * 行锁读取调拨单：过账/作废先锁单，防止并发重复过账。
     */
    InventoryTransfer selectByIdForUpdate(@Param("id") Long id);
}
