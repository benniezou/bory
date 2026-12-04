package com.bory.inv.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.inv.domain.InventoryReservation;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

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
    @Select("SELECT * FROM inv_reservation WHERE id = #{id} AND del_flag = '0' FOR UPDATE")
    InventoryReservation selectByIdForUpdate(@Param("id") Long id);
}
