package com.bory.inventory.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.inventory.domain.InventoryReservation;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 库存预占明细 Mapper
 *
 * @author bory
 * @date 2026-11-30
 */
@Mapper
public interface InventoryReservationMapper extends BaseMapper<InventoryReservation>
{
    /**
     * 行锁读取预占行：释放/核销前锁行，防止并发重复核销。
     */
    InventoryReservation selectByIdForUpdate(@Param("id") Long id);
}
