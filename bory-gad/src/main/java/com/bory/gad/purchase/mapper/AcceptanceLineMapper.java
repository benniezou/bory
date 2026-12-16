package com.bory.gad.purchase.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.purchase.domain.AcceptanceLine;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;

/**
 * 验收明细 Mapper。
 *
 * <p>表本身无 company_id / del_flag，所有写语句必须 JOIN 主表 gad_receipt 取公司谓词；
 * 对请购明细（跨切片）的回写同样是裸 SQL + {@code company_id + del_flag = '0'}。
 */
@Mapper
public interface AcceptanceLineMapper extends BaseMapper<AcceptanceLine> {

    /** 按验收单取明细（明细无租户列，调用方必须已按 company_id 校验过单头）。 */
    @Select("SELECT * FROM gad_receipt_line WHERE receipt_id = #{receiptId} ORDER BY line_no, id")
    java.util.List<AcceptanceLine> selectByReceipt(@Param("receiptId") Long receiptId);

    /** 明细量汇总（单头 total / accepted / rejected 的唯一来源，不接受前端传单头量）。 */
    @Select("SELECT IFNULL(SUM(received_qty), 0) FROM gad_receipt_line WHERE receipt_id = #{receiptId}")
    BigDecimal sumReceived(@Param("receiptId") Long receiptId);

    @Select("SELECT IFNULL(SUM(qualified_qty), 0) FROM gad_receipt_line WHERE receipt_id = #{receiptId}")
    BigDecimal sumQualified(@Param("receiptId") Long receiptId);

    @Select("SELECT IFNULL(SUM(unqualified_qty), 0) FROM gad_receipt_line WHERE receipt_id = #{receiptId}")
    BigDecimal sumUnqualified(@Param("receiptId") Long receiptId);

    /** 明细数量等式复核（服务端强校验：actual = qualified + unqualified，库里出现不等即拒绝任何动作）。 */
    @Select("SELECT COUNT(1) FROM gad_receipt_line WHERE receipt_id = #{receiptId}"
            + " AND received_qty <> qualified_qty + unqualified_qty")
    long countBrokenQtyEquation(@Param("receiptId") Long receiptId);

    /** 草稿重建明细：物理删除（本表无 del_flag，租户谓词经主表 JOIN 取得）。 */
    @Delete("DELETE l FROM gad_receipt_line l JOIN gad_receipt r ON r.id = l.receipt_id"
            + " WHERE r.company_id = #{companyId} AND r.id = #{receiptId} AND r.status = 'DRAFT'")
    int deleteDraftLines(@Param("companyId") Long companyId, @Param("receiptId") Long receiptId);

    /** 明细引用的到货行必须属于本单来源到货登记（02.5.3.2.4 ACC-X01：不允许无来源验收）。 */
    @Select("SELECT ai.arrival_id AS arrivalId, ai.company_id AS companyId, ai.item_id AS itemId,"
            + " ai.request_line_id AS requestLineId, ai.execution_item_id AS executionItemId,"
            + " ai.unit_code AS unitCode, ai.item_code_snapshot AS itemCodeSnapshot,"
            + " ai.item_name_snapshot AS itemNameSnapshot, ai.arrived_qty AS arrivedQty,"
            + " ai.accepted_qty AS acceptedQty, ai.unaccepted_qty AS unacceptedQty, ai.lot_no AS lotNo"
            + " FROM gad_arrival_item ai WHERE ai.id = #{arrivalItemId} AND ai.company_id = #{companyId}"
            + " AND ai.del_flag = '0' LIMIT 1")
    java.util.Map<String, Object> selectArrivalItemAnchor(@Param("companyId") Long companyId,
                                                         @Param("arrivalItemId") Long arrivalItemId);

    /** 入库量回写（同事务，含合格量上限谓词：inventory_qty 不得超过 qualified_qty）。 */
    @Update("UPDATE gad_receipt_line l JOIN gad_receipt r ON r.id = l.receipt_id"
            + " SET l.inventory_qty = l.inventory_qty + #{qty}"
            + " WHERE r.company_id = #{companyId} AND r.del_flag = '0' AND r.status = 'ACCEPTED'"
            + "   AND l.receipt_id = #{receiptId} AND l.id = #{lineId}"
            + "   AND l.qualified_qty - l.inventory_qty >= #{qty}")
    int accumulateInbound(@Param("companyId") Long companyId, @Param("receiptId") Long receiptId,
                          @Param("lineId") Long lineId, @Param("qty") BigDecimal qty);

    /**
     * 跨切片回写：请购明细已验收数量（超收部分不回写，02.1.6 §11.3 A2）。
     *
     * <p>请购明细无 company_id / del_flag，谓词经 gad_purchase_request 取得。
     */
    @Update("UPDATE gad_purchase_request_line l JOIN gad_purchase_request q ON q.id = l.request_id"
            + " SET l.received_qty = l.received_qty + #{qty}, l.updated_at = NOW(3)"
            + " WHERE q.company_id = #{companyId} AND q.del_flag = '0' AND l.id = #{requestLineId}")
    int addRequestReceivedQty(@Param("companyId") Long companyId, @Param("requestLineId") Long requestLineId,
                              @Param("qty") BigDecimal qty);

    /** 跨切片回写：请购明细已入库数量（入库确认同事务）。 */
    @Update("UPDATE gad_purchase_request_line l JOIN gad_purchase_request q ON q.id = l.request_id"
            + " SET l.stocked_qty = l.stocked_qty + #{qty}, l.updated_at = NOW(3)"
            + " WHERE q.company_id = #{companyId} AND q.del_flag = '0' AND l.id = #{requestLineId}")
    int addRequestStockedQty(@Param("companyId") Long companyId, @Param("requestLineId") Long requestLineId,
                             @Param("qty") BigDecimal qty);

    /** 行状态推进（复核通过时按量判定 ACCEPTED / PARTIAL / REJECTED）。 */
    @Update("UPDATE gad_receipt_line l JOIN gad_receipt r ON r.id = l.receipt_id"
            + " SET l.line_status = #{lineStatus}, l.disposition = #{disposition}"
            + " WHERE r.company_id = #{companyId} AND r.del_flag = '0' AND l.receipt_id = #{receiptId}"
            + "   AND l.id = #{lineId}")
    int updateLineStatus(@Param("companyId") Long companyId, @Param("receiptId") Long receiptId,
                         @Param("lineId") Long lineId, @Param("lineStatus") String lineStatus,
                         @Param("disposition") String disposition);

    /** 该到货行是否已被其他未作废验收单占用（防止同批货重复判定）。 */
    @Select("SELECT IFNULL(SUM(l.received_qty), 0) FROM gad_receipt_line l JOIN gad_receipt r ON r.id = l.receipt_id"
            + " WHERE l.arrival_item_id = #{arrivalItemId} AND r.company_id = #{companyId}"
            + "   AND r.del_flag = '0' AND r.status <> 'CANCELLED'")
    BigDecimal sumReceivedOnArrivalItem(@Param("companyId") Long companyId,
                                       @Param("arrivalItemId") Long arrivalItemId);
}
