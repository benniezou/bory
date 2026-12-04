package com.bory.inv.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.inv.domain.StockReceipt;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 入库单主档 Mapper
 *
 * @author bory
 * @date 2026-11-30
 */
@Mapper
public interface StockReceiptMapper extends BaseMapper<StockReceipt>
{
    /**
     * 行锁读取单据：提交/审核/过账/作废都先锁单，防止并发重复过账。
     */
    @Select("SELECT * FROM inv_receipt WHERE id = #{id} AND del_flag = '0' FOR UPDATE")
    StockReceipt selectByIdForUpdate(@Param("id") Long id);
}
