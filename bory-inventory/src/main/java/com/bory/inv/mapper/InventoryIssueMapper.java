package com.bory.inv.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.inv.domain.InventoryIssue;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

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
    @Select("SELECT * FROM inv_issue WHERE id = #{id} AND del_flag = '0' FOR UPDATE")
    InventoryIssue selectByIdForUpdate(@Param("id") Long id);
}
