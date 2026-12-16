package com.bory.gad.purchase.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.purchase.domain.AcceptanceLine;
import com.bory.gad.purchase.domain.StockInboundLine;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.util.List;

/**
 * 入库明细 Mapper。
 *
 * <p>{@code gad_stock_inbound_line} 无 company_id / del_flag，租户与逻辑删除口径一律
 * JOIN 主表 {@code gad_stock_inbound} 取得；唯一键 {@code uk_gad_stock_inbound_receipt_line(receipt_line_id)}
 * 是「同一验收行重复入库」的最后一道闸口，草稿重建明细前先确认无历史占用。
 */
@Mapper
public interface StockInboundLineMapper extends BaseMapper<StockInboundLine> {

    @Select("SELECT * FROM gad_stock_inbound_line WHERE inbound_id = #{inboundId} ORDER BY line_no")
    List<StockInboundLine> selectByInbound(@Param("inboundId") Long inboundId);

    /** 草稿态重建明细：物理删除（本表无 del_flag，且草稿行不存在审计追溯诉求）。 */
    @Delete("DELETE l FROM gad_stock_inbound_line l"
            + " JOIN gad_stock_inbound i ON i.id = l.inbound_id"
            + " WHERE i.company_id = #{companyId} AND i.id = #{inboundId} AND i.status = 'DRAFT'")
    int deleteDraftLines(@Param("companyId") Long companyId, @Param("inboundId") Long inboundId);

    /**
     * 验收单当前可入库行：行已验收合格且合格量尚未全部过账（02.1.7 §6 前置校验）。
     * 主表状态由服务层再校验一次（审核通过前不得入库，02.5.3.2.4 C-19）。
     */
    @Select("SELECT l.* FROM gad_receipt_line l JOIN gad_receipt r ON r.id = l.receipt_id"
            + " WHERE r.company_id = #{companyId} AND r.del_flag = '0' AND r.id = #{receiptId}"
            + "   AND l.line_status = 'ACCEPTED' AND l.qualified_qty - l.inventory_qty > 0"
            + " ORDER BY l.line_no")
    List<AcceptanceLine> selectInboundableLines(@Param("companyId") Long companyId,
                                                @Param("receiptId") Long receiptId);

    /** 单条验收明细的已入库量（重复提交与展示口径一致）。 */
    @Select("SELECT IFNULL(SUM(li.inbound_qty), 0) FROM gad_stock_inbound_line li"
            + " JOIN gad_stock_inbound i ON i.id = li.inbound_id"
            + " WHERE i.company_id = #{companyId} AND i.receipt_id = #{receiptId}"
            + "   AND i.status <> 'CANCELLED' AND li.receipt_line_id = #{receiptLineId}")
    BigDecimal sumInboundOfReceiptLine(@Param("companyId") Long companyId, @Param("receiptId") Long receiptId,
                                       @Param("receiptLineId") Long receiptLineId);

    /**
     * 明细行与验收行的归属一致性校验（02.1.7 §7 位置口径）：
     * 入库地点/物料/单位一律继承验收行，不允许前端另指 md_location（md_location 属主数据模块，
     * 本切片不跨模块校验），因此这里只核对行确实属于该验收单。
     */
    @Select("SELECT COUNT(1) FROM gad_receipt_line l JOIN gad_receipt r ON r.id = l.receipt_id"
            + " WHERE r.company_id = #{companyId} AND r.del_flag = '0' AND r.id = #{receiptId}"
            + "   AND l.id = #{receiptLineId}")
    long countReceiptLine(@Param("companyId") Long companyId, @Param("receiptId") Long receiptId,
                          @Param("receiptLineId") Long receiptLineId);

    /** 验收行的入库锚点（物料/单位/批次/目标地点/合格量），供服务端重算明细，不信任前端。 */
    @Select("SELECT l.* FROM gad_receipt_line l JOIN gad_receipt r ON r.id = l.receipt_id"
            + " WHERE r.company_id = #{companyId} AND r.del_flag = '0' AND r.id = #{receiptId}"
            + "   AND l.id = #{receiptLineId}")
    AcceptanceLine selectReceiptLineAnchor(@Param("companyId") Long companyId, @Param("receiptId") Long receiptId,
                                           @Param("receiptLineId") Long receiptLineId);
}
