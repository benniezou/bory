package com.bory.inventory.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.inventory.domain.InventoryCount;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 库存盘点单主档 Mapper
 *
 * @author bory
 * @date 2026-11-30
 */
@Mapper
public interface InventoryCountMapper extends BaseMapper<InventoryCount>
{
    /**
     * 行锁读取盘点单：过账/作废先锁单，防止并发重复过账。
     */
    InventoryCount selectByIdForUpdate(@Param("id") Long id);
}
