package com.bory.gad.purchase.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

/**
 * 采购看板只读聚合（GAD-02 采购看板菜单 4700）。
 *
 * <p>看板不建物理汇总表，计数与金额一律实时算；每条 SQL 都必须带 company_id 谓词，
 * 范围由服务层用 {@code CompanyScope} 收窄后传入，这里不接受「全表」退化查询。
 * 状态字面量与各单据状态机保持一致，改状态机要同步改这里。
 */
public interface SupplyDashboardMapper {

    /** 待确认物品（02.1.1 §10：PENDING_CONFIRM 只能确认或驳回）。 */
    @Select({"<script>",
            "SELECT COUNT(1) FROM gad_item WHERE del_flag = '0' AND status = 'PENDING_CONFIRM'",
            "AND company_id IN <foreach collection='companyIds' item='c' open='(' separator=',' close=')'>#{c}</foreach>",
            "</script>"})
    Long countPendingConfirmItem(@Param("companyIds") List<Long> companyIds);

    /** 待审核请购（02.1.3：审核维度已提交、尚未出结论）。 */
    @Select({"<script>",
            "SELECT COUNT(1) FROM gad_purchase_request WHERE del_flag = '0' AND review_status = 'SUBMITTED'",
            "AND company_id IN <foreach collection='companyIds' item='c' open='(' separator=',' close=')'>#{c}</foreach>",
            "</script>"})
    Long countPendingReviewRequest(@Param("companyIds") List<Long> companyIds);

    /** 待派发采购任务（02.1.4：DRAFT 尚未派发）。 */
    @Select({"<script>",
            "SELECT COUNT(1) FROM gad_purchase_task WHERE del_flag = '0' AND status = 'DRAFT'",
            "AND company_id IN <foreach collection='companyIds' item='c' open='(' separator=',' close=')'>#{c}</foreach>",
            "</script>"})
    Long countUnassignedTask(@Param("companyIds") List<Long> companyIds);

    /** 进行中的采购任务（已派发未完成）。 */
    @Select({"<script>",
            "SELECT COUNT(1) FROM gad_purchase_task WHERE del_flag = '0' AND status IN ('ASSIGNED','IN_PROGRESS','PARTIAL_COMPLETED')",
            "AND company_id IN <foreach collection='companyIds' item='c' open='(' separator=',' close=')'>#{c}</foreach>",
            "<if test='operatorId != null'>AND id IN (SELECT task_id FROM gad_purchase_task_assignee",
            "  WHERE del_flag = '0' AND revoked_at IS NULL AND user_id = #{operatorId})</if>",
            "</script>"})
    Long countInProgressTask(@Param("companyIds") List<Long> companyIds, @Param("operatorId") Long operatorId);

    /** 待确认执行单（02.1.5：SUBMITTED 等待确认人处理）。 */
    @Select({"<script>",
            "SELECT COUNT(1) FROM gad_purchase_execution WHERE del_flag = '0' AND status = 'SUBMITTED'",
            "AND company_id IN <foreach collection='companyIds' item='c' open='(' separator=',' close=')'>#{c}</foreach>",
            "<if test='excludeOperatorId != null'>AND executor_id <![CDATA[<>]]> #{excludeOperatorId}</if>",
            "</script>"})
    Long countPendingConfirmExecution(@Param("companyIds") List<Long> companyIds,
                                     @Param("excludeOperatorId") Long excludeOperatorId);

    /** 待验收到货（02.1.6：已登记或部分验收）。 */
    @Select({"<script>",
            "SELECT COUNT(1) FROM gad_arrival WHERE del_flag = '0' AND status IN ('REGISTERED','PARTIAL_ACCEPTED')",
            "AND company_id IN <foreach collection='companyIds' item='c' open='(' separator=',' close=')'>#{c}</foreach>",
            "</script>"})
    Long countPendingAcceptance(@Param("companyIds") List<Long> companyIds);

    /** 已验收未入库（02.1.7 前置：验收通过前不得入库，通过后必须入库）。 */
    @Select({"<script>",
            "SELECT COUNT(1) FROM gad_receipt WHERE del_flag = '0' AND status = 'ACCEPTED' AND inbound_status <![CDATA[<>]]> 'COMPLETED'",
            "AND company_id IN <foreach collection='companyIds' item='c' open='(' separator=',' close=')'>#{c}</foreach>",
            "</script>"})
    Long countPendingInbound(@Param("companyIds") List<Long> companyIds);

    /** 待复核/待确认入库单（02.1.7：提交人 operator_id 不得是确认人）。 */
    @Select({"<script>",
            "SELECT COUNT(1) FROM gad_stock_inbound WHERE del_flag = '0'",
            "AND (review_status = 'PENDING' OR (status = 'DRAFT' AND confirmed_by IS NULL))",
            "AND company_id IN <foreach collection='companyIds' item='c' open='(' separator=',' close=')'>#{c}</foreach>",
            "<if test='excludeOperatorId != null'>AND operator_id <![CDATA[<>]]> #{excludeOperatorId}</if>",
            "</script>"})
    Long countPendingInboundReview(@Param("companyIds") List<Long> companyIds,
                                   @Param("excludeOperatorId") Long excludeOperatorId);

    /** 未结异常工单（02.1.10：OPEN/ASSIGNED/PROCESSING 均为在办）。 */
    @Select({"<script>",
            "SELECT COUNT(1) FROM gad_business_exception WHERE del_flag = '0' AND status IN ('OPEN','ASSIGNED','PROCESSING')",
            "AND company_id IN <foreach collection='companyIds' item='c' open='(' separator=',' close=')'>#{c}</foreach>",
            "<if test='operatorId != null'>AND (assigned_to = #{operatorId} OR created_by = #{operatorId})</if>",
            "</script>"})
    Long countOpenException(@Param("companyIds") List<Long> companyIds, @Param("operatorId") Long operatorId);

    /** 未结对账差异（02.1.8：差异按期滚动，结清或升级才离开本集合）。 */
    @Select({"<script>",
            "SELECT COUNT(1) FROM gad_reconciliation_diff WHERE del_flag = '0' AND status IN ('OPEN','CARRY_FORWARD','PROCESSING','ESCALATED')",
            "AND company_id IN <foreach collection='companyIds' item='c' open='(' separator=',' close=')'>#{c}</foreach>",
            "<if test='periodKey != null'>AND current_period_key = #{periodKey}</if>",
            "</script>"})
    Long countOpenReconciliationDiff(@Param("companyIds") List<Long> companyIds, @Param("periodKey") String periodKey);

    /** 升级中的对账差异（滚动 ≥3 期，02.1.8 要求上报处理）。 */
    @Select({"<script>",
            "SELECT COUNT(1) FROM gad_reconciliation_diff WHERE del_flag = '0' AND carry_periods >= 3",
            "AND status IN ('OPEN','CARRY_FORWARD','PROCESSING','ESCALATED')",
            "AND company_id IN <foreach collection='companyIds' item='c' open='(' separator=',' close=')'>#{c}</foreach>",
            "</script>"})
    Long countEscalatedReconciliationDiff(@Param("companyIds") List<Long> companyIds);

    /** 在办结账批次（02.1.8 §月度结账：DRAFT/SUBMITTED/REVIEWED 未定稿）。 */
    @Select({"<script>",
            "SELECT COUNT(1) FROM gad_month_close WHERE del_flag = '0' AND status IN ('DRAFT','SUBMITTED','REVIEWED','REJECTED')",
            "AND company_id IN <foreach collection='companyIds' item='c' open='(' separator=',' close=')'>#{c}</foreach>",
            "</script>"})
    Long countOpenMonthClose(@Param("companyIds") List<Long> companyIds);

    /**
     * 期间四类金额（台账视图口径）：按币种分组，跨币种不得相加。
     *
     * <p>SUM 在全为 NULL 时返回 NULL，正是「财务付款缺失不能写 0」的口径；
     * 覆盖率分子分母由服务层用非空计数计算，不在 SQL 里补 0。
     */
    @Select({"<script>",
            "SELECT currency_code AS currencyCode,",
            "       SUM(procurement_amount) AS procurementAmount,",
            "       SUM(acceptance_amount) AS acceptanceAmount,",
            "       SUM(invoice_amount) AS invoiceAmount,",
            "       SUM(payment_amount) AS paymentAmount,",
            "       COUNT(1) AS executionRows,",
            "       SUM(CASE WHEN invoice_amount IS NULL THEN 0 ELSE 1 END) AS invoiceRows,",
            "       SUM(CASE WHEN payment_amount IS NULL THEN 0 ELSE 1 END) AS paymentRows",
            "FROM v_gad_purchase_ledger WHERE 1 = 1",
            "AND company_id IN <foreach collection='companyIds' item='c' open='(' separator=',' close=')'>#{c}</foreach>",
            "<if test='periodKey != null'>AND period_key = #{periodKey}</if>",
            "GROUP BY currency_code",
            "</script>"})
    List<Map<String, Object>> selectPeriodAmounts(@Param("companyIds") List<Long> companyIds,
                                                  @Param("periodKey") String periodKey);
}
