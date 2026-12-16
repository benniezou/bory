package com.bory.gad.purchase.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.purchase.domain.Acceptance;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;

/**
 * 验收单 Mapper。
 *
 * <p>状态推进一律裸 SQL + 原状态谓词（CAS），不依赖通用「改状态」入口：
 * 状态由具体业务动作触发，且必须与留痕同事务（02.5.3.1 ST-04）。
 */
@Mapper
public interface AcceptanceMapper extends BaseMapper<Acceptance> {

    /** 提交：DRAFT → SUBMITTED（同句写提交人与验收执行人）。 */
    @Update("UPDATE gad_receipt SET status = 'SUBMITTED', submitted_by = #{operatorId}, submitted_at = NOW(3),"
            + " inspector_id = #{inspectorId}, inspected_at = NOW(3), updated_by = #{operatorId},"
            + " updated_at = NOW(3), version_no = version_no + 1"
            + " WHERE company_id = #{companyId} AND id = #{id} AND status = 'DRAFT' AND del_flag = '0'")
    int submit(@Param("companyId") Long companyId, @Param("id") Long id,
               @Param("operatorId") Long operatorId, @Param("inspectorId") Long inspectorId);

    /**
     * 复核通过：SUBMITTED → ACCEPTED，审核结论与量能同句落库。
     *
     * <p>{@code need_review = '1'} 时复核人不得等于验收人/创建人，由服务层先判后写；
     * 本语句只保证状态与原版本谓词。
     */
    @Update("UPDATE gad_receipt SET status = 'ACCEPTED', review_result = #{reviewResult},"
            + " review_comment = #{comment}, reviewer_confirm_id = #{operatorId}, reviewer_confirm_at = NOW(3),"
            + " accepted_qty = #{acceptedQty}, rejected_qty = #{rejectedQty}, total_qty = #{totalQty},"
            + " updated_by = #{operatorId}, updated_at = NOW(3), version_no = version_no + 1"
            + " WHERE company_id = #{companyId} AND id = #{id} AND status = 'SUBMITTED' AND del_flag = '0'")
    int approve(@Param("companyId") Long companyId, @Param("id") Long id,
                @Param("reviewResult") String reviewResult, @Param("comment") String comment,
                @Param("acceptedQty") BigDecimal acceptedQty, @Param("rejectedQty") BigDecimal rejectedQty,
                @Param("totalQty") BigDecimal totalQty, @Param("operatorId") Long operatorId);

    /** 复核退回：SUBMITTED → REJECTED（终态，复检另开新单，不覆盖本次结论）。 */
    @Update("UPDATE gad_receipt SET status = 'REJECTED', review_result = 'REJECTED',"
            + " review_comment = #{comment}, reviewer_confirm_id = #{operatorId}, reviewer_confirm_at = NOW(3),"
            + " updated_by = #{operatorId}, updated_at = NOW(3), version_no = version_no + 1"
            + " WHERE company_id = #{companyId} AND id = #{id} AND status = 'SUBMITTED' AND del_flag = '0'")
    int reject(@Param("companyId") Long companyId, @Param("id") Long id,
               @Param("comment") String comment, @Param("operatorId") Long operatorId);

    /** 作废：仅草稿可作废（已提交的结论必须走复核，避免绕过判定）。 */
    @Update("UPDATE gad_receipt SET status = 'CANCELLED', updated_by = #{operatorId}, updated_at = NOW(3),"
            + " version_no = version_no + 1"
            + " WHERE company_id = #{companyId} AND id = #{id} AND status = 'DRAFT' AND del_flag = '0'")
    int cancel(@Param("companyId") Long companyId, @Param("id") Long id, @Param("operatorId") Long operatorId);

    /**
     * 入库维度重算（入库确认后调用；与 {@code status} 分列，不得互相推导）。
     *
     * <p>口径：已入库量 0 → NOT_INBOUND；小于合格量 → PARTIAL；否则 COMPLETED。
     */
    @Update("UPDATE gad_receipt r SET r.inbound_status = CASE"
            + " WHEN IFNULL((SELECT SUM(l.inventory_qty) FROM gad_receipt_line l WHERE l.receipt_id = r.id), 0) <= 0"
            + "      THEN 'NOT_INBOUND'"
            + " WHEN IFNULL((SELECT SUM(l.inventory_qty) FROM gad_receipt_line l WHERE l.receipt_id = r.id), 0)"
            + "      < r.accepted_qty THEN 'PARTIAL'"
            + "      ELSE 'COMPLETED' END"
            + " WHERE r.company_id = #{companyId} AND r.id = #{id} AND r.del_flag = '0'")
    int refreshInboundStatus(@Param("companyId") Long companyId, @Param("id") Long id);

    /** 来源验收单快照（入库建单的服务端二次校验用：状态、复核标志、公司归属一并取回）。 */
    @Select("SELECT r.id AS receiptId, r.receipt_no AS receiptNo, r.status AS status,"
            + " r.need_review AS needReview, r.inbound_status AS inboundStatus, r.closed_flag AS closedFlag,"
            + " r.task_id AS taskId, r.request_id AS requestId, r.supplier_id AS supplierId,"
            + " r.execution_id AS executionId, r.arrival_id AS arrivalId, r.receipt_date AS receiptDate"
            + " FROM gad_receipt r WHERE r.company_id = #{companyId} AND r.id = #{id} AND r.del_flag = '0' LIMIT 1")
    java.util.Map<String, Object> selectReceiptAnchor(@Param("companyId") Long companyId,
                                                     @Param("id") Long id);

    /** 同一到货登记下已存在的验收单数（验收单号派生用）。 */
    @Select("SELECT COUNT(1) FROM gad_receipt WHERE company_id = #{companyId} AND arrival_id = #{arrivalId}"
            + " AND del_flag = '0'")
    long countByArrival(@Param("companyId") Long companyId, @Param("arrivalId") Long arrivalId);

    /** 单号占用探测（派生单号的顺延重试用；最终仍由 uk_gad_receipt_no 兜底并发）。 */
    @Select("SELECT COUNT(1) FROM gad_receipt WHERE company_id = #{companyId} AND receipt_no = #{receiptNo}")
    long countByReceiptNo(@Param("companyId") Long companyId, @Param("receiptNo") String receiptNo);
}
