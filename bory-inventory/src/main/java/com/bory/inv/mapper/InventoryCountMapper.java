package com.bory.inv.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.inv.domain.InventoryCount;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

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
    @Select("SELECT * FROM inv_count WHERE id = #{id} AND del_flag = '0' FOR UPDATE")
    InventoryCount selectByIdForUpdate(@Param("id") Long id);
}
