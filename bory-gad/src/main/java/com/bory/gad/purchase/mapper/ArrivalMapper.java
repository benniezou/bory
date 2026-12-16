package com.bory.gad.purchase.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.purchase.domain.Arrival;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;
import java.util.Map;

/**
 * 到货登记 Mapper。
 *
 * <p>跨切片读取（执行单 / 请购单 / 请购明细 / 执行明细）一律裸 SQL，
 * 且 WHERE 必带 {@code company_id + del_flag = '0'}（归属锚点表上没有 company_id 时，
 * 经主表 JOIN 取得），不 import 其它切片的实体类。
 */
@Mapper
public interface ArrivalMapper extends BaseMapper<Arrival> {

    /** 执行单锚点：到货的 request_id / task_id / 供应商一律由服务端按执行单反查，不接受前端传值。 */
    @Select("SELECT e.request_id AS requestId, e.task_id AS taskId, e.supplier_id AS supplierId,"
            + " e.supplier_name_snapshot AS supplierNameSnapshot, e.status AS executionStatus"
            + " FROM gad_purchase_execution e WHERE e.id = #{executionId} AND e.company_id = #{companyId}"
            + " AND e.del_flag = '0' LIMIT 1")
    Map<String, Object> selectExecutionAnchor(@Param("companyId") Long companyId,
                                             @Param("executionId") Long executionId);

    /** 请购单存在性（同公司、未删除）。 */
    @Select("SELECT COUNT(1) FROM gad_purchase_request q WHERE q.id = #{requestId} AND q.company_id = #{companyId}"
            + " AND q.del_flag = '0'")
    long countRequest(@Param("companyId") Long companyId, @Param("requestId") Long requestId);

    /** 请购明细锚点（表无 company_id，经请购单 JOIN 收窄）。 */
    @Select("SELECT l.request_id AS requestId, l.item_id AS itemId, l.item_code_snapshot AS itemCodeSnapshot,"
            + " l.item_name_snapshot AS itemNameSnapshot, l.unit_code AS unitCode,"
            + " l.stock_unit_code AS stockUnitCode, l.conversion_factor AS conversionFactor,"
            + " l.requested_qty AS requestedQty, l.ordered_qty AS orderedQty,"
            + " l.received_qty AS lineReceivedQty, l.purchased_qty AS purchasedQty, l.line_type AS lineType"
            + " FROM gad_purchase_request_line l JOIN gad_purchase_request q ON q.id = l.request_id"
            + " WHERE l.id = #{requestLineId} AND q.company_id = #{companyId} AND q.del_flag = '0' LIMIT 1")
    Map<String, Object> selectRequestLineAnchor(@Param("companyId") Long companyId,
                                               @Param("requestLineId") Long requestLineId);

    /** 执行明细锚点（表无 company_id，经执行单 JOIN 收窄）。 */
    @Select("SELECT ei.execution_id AS executionId, ei.request_line_id AS requestLineId, ei.item_id AS itemId,"
            + " ei.purchased_qty AS purchasedQty, ei.unit_code AS unitCode"
            + " FROM gad_purchase_execution_item ei JOIN gad_purchase_execution e ON e.id = ei.execution_id"
            + " WHERE ei.id = #{executionItemId} AND e.company_id = #{companyId} AND e.del_flag = '0' LIMIT 1")
    Map<String, Object> selectExecutionItemAnchor(@Param("companyId") Long companyId,
                                                  @Param("executionItemId") Long executionItemId);

    /** 物品档案存在性（只取快照字段，跨切片读取）。 */
    @Select("SELECT i.item_code AS itemCode, i.item_name AS itemName, i.unit_code AS unitCode,"
            + " i.stock_unit_code AS stockUnitCode, i.purchase_conversion AS purchaseConversion"
            + " FROM gad_item i WHERE i.id = #{itemId} AND i.company_id = #{companyId} AND i.del_flag = '0' LIMIT 1")
    Map<String, Object> selectItemSnapshot(@Param("companyId") Long companyId, @Param("itemId") Long itemId);

    /**
     * 状态 CAS 刷新（验收回写触发）。
     *
     * <p>裸 SQL 且 WHERE 带 company_id + del_flag + 原状态，避免「读—改—写」期间的丢更新；
     * 状态只允许 REGISTERED/PARTIAL_ACCEPTED/ACCEPTED/REJECTED 之间前进，回退由 from 值锁死。
     */
    @Update("UPDATE gad_arrival SET status = #{toStatus}, updated_by = #{operatorId}, updated_at = NOW(3),"
            + " version_no = version_no + 1"
            + " WHERE company_id = #{companyId} AND id = #{id} AND status = #{fromStatus} AND del_flag = '0'")
    int casStatus(@Param("companyId") Long companyId, @Param("id") Long id,
                  @Param("fromStatus") String fromStatus, @Param("toStatus") String toStatus,
                  @Param("operatorId") Long operatorId);

    /** 作废（仅未进入验收的登记可作废）。 */
    @Update("UPDATE gad_arrival SET status = 'CANCELLED', remark = CASE WHEN #{reason} IS NULL THEN remark"
            + " ELSE CONCAT(IFNULL(remark, ''), '；作废原因：', #{reason}) END,"
            + " updated_by = #{operatorId}, updated_at = NOW(3), version_no = version_no + 1"
            + " WHERE company_id = #{companyId} AND id = #{id} AND status = 'REGISTERED' AND del_flag = '0'")
    int cancel(@Param("companyId") Long companyId, @Param("id") Long id,
               @Param("reason") String reason, @Param("operatorId") Long operatorId);

    /** 该登记是否已被非作废验收单引用（有引用不得编辑/作废，02.1.6 §4.2 不覆盖历史）。 */
    @Select("SELECT COUNT(1) FROM gad_receipt r WHERE r.arrival_id = #{arrivalId} AND r.company_id = #{companyId}"
            + " AND r.del_flag = '0' AND r.status <> 'CANCELLED'")
    long countActiveReceipts(@Param("companyId") Long companyId, @Param("arrivalId") Long arrivalId);

    /** 批量引用探测：列表动作计算用，避免逐行 countActiveReceipts 造成 N+1。 */
    @Select("<script>SELECT DISTINCT r.arrival_id FROM gad_receipt r WHERE r.company_id = #{companyId}"
            + " AND r.del_flag = '0' AND r.status &lt;&gt; 'CANCELLED' AND r.arrival_id IN"
            + " <foreach collection='arrivalIds' item='arrivalId' open='(' separator=',' close=')'>#{arrivalId}</foreach>"
            + "</script>")
    List<Long> listReferencedArrivalIds(@Param("companyId") Long companyId,
                                        @Param("arrivalIds") List<Long> arrivalIds);
}
