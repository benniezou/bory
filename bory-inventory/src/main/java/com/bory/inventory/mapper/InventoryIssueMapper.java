package com.bory.inventory.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.inventory.domain.InventoryIssue;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 出库单主档 Mapper
 *
 * @author bory
 * @date 2026-11-30
 */
@Mapper
public interface InventoryIssueMapper extends BaseMapper<InventoryIssue>
{
    /**
     * 行锁读取出库单：过账/作废先锁单，防止并发重复过账。
     */
    InventoryIssue selectByIdForUpdate(@Param("id") Long id);
}
