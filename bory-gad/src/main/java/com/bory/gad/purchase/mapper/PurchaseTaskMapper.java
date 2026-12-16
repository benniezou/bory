package com.bory.gad.purchase.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.purchase.domain.PurchaseTask;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;
import java.util.Map;

/**
 * 采购任务 Mapper。
 *
 * <p>跨切片读取请购域（gad_purchase_request / gad_purchase_request_line）只用裸 SQL，
 * 且 WHERE 必带 company_id + del_flag='0'；跨切片回写同样带 company_id 谓词。
 */
@Mapper
public interface PurchaseTaskMapper extends BaseMapper<PurchaseTask> {

    /** 请购单可分派性校验（任务锚点来源）：仅已审核通过且在途的请购可拆任务。 */
    @Select("SELECT r.id AS id, r.request_no AS requestNo, r.applicant_id AS applicantId,"
            + " r.applicant_dept_id AS applicantDeptId, r.demand_type AS demandType,"
            + " r.currency_code AS currencyCode, r.required_date AS requiredDate,"
            + " r.delivery_location_id AS deliveryLocationId, r.delivery_address_snapshot AS deliveryAddressSnapshot,"
            + " r.status AS status, r.review_status AS reviewStatus, r.closed_flag AS closedFlag"
            + " FROM gad_purchase_request r"
            + " WHERE r.id = #{requestId} AND r.company_id = #{companyId} AND r.del_flag = '0'")
    Map<String, Object> selectRequestForAssign(@Param("companyId") Long companyId,
                                               @Param("requestId") Long requestId);

    /** 请购明细读取（含分类，用于限额校验与快照复制）。 */
    @Select("SELECT l.id AS id, l.request_id AS requestId, l.line_no AS lineNo, l.item_id AS itemId,"
            + " l.item_code_snapshot AS itemCodeSnapshot,"
            + " l.item_name_snapshot AS itemNameSnapshot, l.category_id AS categoryId,"
            + " l.category_name_snapshot AS categoryNameSnapshot,"
            + " l.specification_snapshot AS specificationSnapshot, l.unit_code AS unitCode,"
            + " l.stock_unit_code AS stockUnitCode, l.conversion_factor AS conversionFactor,"
            + " l.requested_qty AS requestedQty, l.approved_qty AS approvedQty, l.assigned_qty AS assignedQty,"
            + " l.purchased_qty AS purchasedQty, l.cancelled_qty AS cancelledQty, l.line_status AS lineStatus,"
            + " r.request_no AS requestNo, r.status AS requestStatus, r.review_status AS requestReviewStatus"
            + " FROM gad_purchase_request_line l JOIN gad_purchase_request r ON r.id = l.request_id"
            + " WHERE l.id = #{requestLineId} AND r.company_id = #{companyId}"
            + "   AND r.del_flag = '0' AND l.del_flag = '0'"
            + " LIMIT 1")
    Map<String, Object> selectRequestLine(@Param("companyId") Long companyId,
                                          @Param("requestLineId") Long requestLineId);

    /**
     * 回写请购明细已采购数量（执行确认后，增量可为负=红冲）。
     * 条件兜底：结果不得为负，防止越权/越量回写。
     */
    @Update("UPDATE gad_purchase_request_line l JOIN gad_purchase_request r ON r.id = l.request_id"
            + " SET l.purchased_qty = l.purchased_qty + #{delta}, l.updated_at = NOW(3)"
            + " WHERE l.id = #{requestLineId} AND r.company_id = #{companyId} AND r.del_flag = '0'"
            + "   AND l.purchased_qty + #{delta} >= 0")
    int addRequestLinePurchasedQty(@Param("companyId") Long companyId,
                                   @Param("requestLineId") Long requestLineId,
                                   @Param("delta") BigDecimal delta);

    /** 任务取消回写请购明细取消量（02.1.4 §9：整行取消部分），同样带 company_id 谓词。 */
    @Update("UPDATE gad_purchase_request_line l JOIN gad_purchase_request r ON r.id = l.request_id"
            + " SET l.cancelled_qty = LEAST(l.cancelled_qty + #{delta}, l.requested_qty - l.purchased_qty),"
            + "     l.updated_at = NOW(3)"
            + " WHERE l.id = #{requestLineId} AND r.company_id = #{companyId} AND r.del_flag = '0'"
            + "   AND #{delta} > 0")
    int addRequestLineCancelledQty(@Param("companyId") Long companyId,
                                   @Param("requestLineId") Long requestLineId,
                                   @Param("delta") BigDecimal delta);

    /** 执行人数据范围：分派给我的活跃任务数（后端注入操作人，不接受前端传值）。 */
    @Select("SELECT COUNT(1) FROM gad_purchase_task t"
            + " WHERE t.company_id = #{companyId} AND t.del_flag = '0'"
            + "   AND (t.owner_user_id = #{userId} OR EXISTS (SELECT 1 FROM gad_purchase_task_assignee a"
            + "        WHERE a.task_id = t.id AND a.user_id = #{userId} AND a.del_flag = '0'"
            + "          AND a.revoked_at IS NULL))")
    long countTasksOfUser(@Param("companyId") Long companyId, @Param("userId") Long userId);
}
