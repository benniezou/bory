package com.bory.inv.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.inv.domain.StockReceiptItem;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 入库单明细 Mapper
 *
 * @author bory
 * @date 2026-11-30
 */
@Mapper
public interface StockReceiptItemMapper extends BaseMapper<StockReceiptItem>
{
    /**
     * 物理删除某单据的全部明细行，用于草稿整单替换。
     * <p>
     * 唯一键 uk_inv_item_line 是 (receipt_id, line_no)，逻辑删除会把旧行留在表里
     * 导致同号行无法重新插入，因此草稿替换必须物理删除（草稿行的历史价值由单据日志承担）。
     * </p>
     */
    @Delete("DELETE FROM inv_receipt_item WHERE receipt_id = #{receiptId}")
    int deleteByReceiptId(@Param("receiptId") Long receiptId);
}
