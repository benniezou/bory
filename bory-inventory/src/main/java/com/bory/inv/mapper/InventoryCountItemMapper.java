package com.bory.inv.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.inv.domain.InventoryCountItem;
import org.apache.ibatis.annotations.Delete;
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
    @Delete("DELETE FROM inv_count_item WHERE count_id = #{countId}")
    int deleteByCountId(@Param("countId") Long countId);
}
