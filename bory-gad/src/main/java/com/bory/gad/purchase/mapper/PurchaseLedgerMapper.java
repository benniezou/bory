package com.bory.gad.purchase.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.purchase.domain.PurchaseLedgerView;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

/**
 * 采购台账视图取数（视图 v_gad_purchase_ledger + 四类金额来源）。
 *
 * <p>本 Mapper 只读：台账是视图不是物理表（02.1.8 M1），不存在写台账的语句。
 * 跨切片读执行、验收、发票事实时必须带 company_id 谓词（多租户收窄在服务端做，不信前端）。
 * 金额一律按币种分组返回，跨币种不相加（02.1.9 §4.3）。
 */
@Mapper
public interface PurchaseLedgerMapper extends BaseMapper<PurchaseLedgerView> {

    /**
     * 台账分页（含「已确认未开票」过滤）。
     *
     * <p>视图没有发票列，未开票判定只能 NOT EXISTS 反查发票登记的 execution_refs；
     * 所有谓词都带 company_id，视图本身跨公司。
     */
    @Select("<script>"
            + "SELECT v.* FROM v_gad_purchase_ledger v WHERE v.company_id = #{companyId}"
            + "<if test='periodKey != null and periodKey != \"\"'> AND v.period_key = #{periodKey}</if>"
            + "<if test='startPeriod != null and startPeriod != \"\"'> AND v.period_key &gt;= #{startPeriod}</if>"
            + "<if test='endPeriod != null and endPeriod != \"\"'> AND v.period_key &lt;= #{endPeriod}</if>"
            + "<if test='supplierId != null'> AND v.supplier_id = #{supplierId}</if>"
            + "<if test='executorId != null'> AND v.executor_id = #{executorId}</if>"
            + "<if test='executionType != null and executionType != \"\"'> AND v.execution_type = #{executionType}</if>"
            + "<if test='currencyCode != null and currencyCode != \"\"'> AND v.currency_code = #{currencyCode}</if>"
            + "<if test='keyword != null and keyword != \"\"'>"
            + " AND (v.execution_no LIKE CONCAT('%', #{keyword}, '%') OR v.po_ref_no LIKE CONCAT('%', #{keyword}, '%')"
            + "   OR v.supplier_name_snapshot LIKE CONCAT('%', #{keyword}, '%'))</if>"
            + "<if test='uninvoicedOnly'> AND NOT EXISTS (SELECT 1 FROM gad_invoice_register i"
            + "   WHERE i.company_id = v.company_id AND i.del_flag = '0' AND i.execution_refs IS NOT NULL"
            + "   AND JSON_CONTAINS(i.execution_refs, CAST(v.execution_id AS JSON)))</if>"
            + " ORDER BY v.purchase_date DESC, v.execution_id DESC"
            + "</script>")
    com.baomidou.mybatisplus.core.metadata.IPage<PurchaseLedgerView> selectLedgerPage(
            com.baomidou.mybatisplus.extension.plugins.pagination.Page<PurchaseLedgerView> page,
            @Param("companyId") Long companyId, @Param("periodKey") String periodKey,
            @Param("startPeriod") String startPeriod, @Param("endPeriod") String endPeriod,
            @Param("supplierId") Long supplierId, @Param("executorId") Long executorId,
            @Param("executionType") String executionType, @Param("currencyCode") String currencyCode,
            @Param("keyword") String keyword, @Param("uninvoicedOnly") boolean uninvoicedOnly);

    /** 采购发生净额：Σ已确认执行金额（含冲销负数），不再重复减退库（裁决 1）。 */
    @Select("SELECT currency_code AS currencyCode, IFNULL(SUM(procurement_amount), 0) AS procurementAmount,"
            + " COUNT(1) AS rowCount"
            + " FROM v_gad_purchase_ledger WHERE company_id = #{companyId}"
            + " AND period_key >= #{startPeriod} AND period_key <= #{endPeriod}"
            + " GROUP BY currency_code ORDER BY currency_code")
    List<Map<String, Object>> sumProcurementByCurrency(@Param("companyId") Long companyId,
                                                       @Param("startPeriod") String startPeriod,
                                                       @Param("endPeriod") String endPeriod);

    /** 单期间采购发生额（月结快照用）。 */
    @Select("SELECT currency_code AS currencyCode, IFNULL(SUM(procurement_amount), 0) AS procurementAmount,"
            + " COUNT(1) AS rowCount"
            + " FROM v_gad_purchase_ledger WHERE company_id = #{companyId} AND period_key = #{periodKey}"
            + " GROUP BY currency_code ORDER BY currency_code")
    List<Map<String, Object>> sumProcurementByPeriod(@Param("companyId") Long companyId,
                                                     @Param("periodKey") String periodKey);

    /** 冲销单形成的退货金额：仅分析展示列，不参与净额（02.1.8 §6）。 */
    @Select("SELECT currency_code AS currencyCode, IFNULL(SUM(ABS(procurement_amount)), 0) AS returnAmount,"
            + " COUNT(1) AS rowCount"
            + " FROM v_gad_purchase_ledger WHERE company_id = #{companyId} AND procurement_amount < 0"
            + " AND period_key >= #{startPeriod} AND period_key <= #{endPeriod}"
            + " GROUP BY currency_code ORDER BY currency_code")
    List<Map<String, Object>> sumReversalByCurrency(@Param("companyId") Long companyId,
                                                    @Param("startPeriod") String startPeriod,
                                                    @Param("endPeriod") String endPeriod);

    /**
     * 验收净额：合格金额 − ACCEPTANCE_RETURN（STOCK_RETURN 已计入冲销，不再减，裁决 6 / 02.1.9 §4.2）。
     *
     * <p>期间归属按验收确认日（inspected_at），无确认时间回落到货日，口径写在列名注释里。
     */
    @Select("SELECT COALESCE(NULLIF(DATE_FORMAT(COALESCE(rc.inspected_at, rc.receipt_date), '%Y%m'), '000000'),"
            + " DATE_FORMAT(rc.receipt_date, '%Y%m')) AS periodKey,"
            + " IFNULL(SUM(CASE WHEN rl.return_type = 'ACCEPTANCE_RETURN'"
            + "  THEN -COALESCE(rl.amount, rl.unit_price * rl.qualified_qty, 0)"
            + "  ELSE COALESCE(rl.amount, rl.unit_price * rl.qualified_qty, 0) END), 0) AS acceptanceAmount,"
            + " COUNT(1) AS rowCount"
            + " FROM gad_receipt rc JOIN gad_receipt_line rl ON rl.receipt_id = rc.id"
            + " WHERE rc.company_id = #{companyId} AND rc.del_flag = '0' AND rc.status = 'ACCEPTED'"
            + "   AND rl.line_status <> 'CANCELLED'"
            + "   AND DATE_FORMAT(COALESCE(rc.inspected_at, rc.receipt_date), '%Y%m') >= #{startPeriod}"
            + "   AND DATE_FORMAT(COALESCE(rc.inspected_at, rc.receipt_date), '%Y%m') <= #{endPeriod}"
            + " GROUP BY periodKey ORDER BY periodKey")
    List<Map<String, Object>> sumAcceptanceByPeriod(@Param("companyId") Long companyId,
                                                    @Param("startPeriod") String startPeriod,
                                                    @Param("endPeriod") String endPeriod);

    /** 单笔执行的验收金额（台账补齐验收列，只取已验收单）。 */
    @Select("SELECT IFNULL(SUM(CASE WHEN rl.return_type = 'ACCEPTANCE_RETURN'"
            + "  THEN -COALESCE(rl.amount, rl.unit_price * rl.qualified_qty, 0)"
            + "  ELSE COALESCE(rl.amount, rl.unit_price * rl.qualified_qty, 0) END), 0)"
            + " FROM gad_receipt rc JOIN gad_receipt_line rl ON rl.receipt_id = rc.id"
            + " WHERE rc.company_id = #{companyId} AND rc.execution_id = #{executionId}"
            + "   AND rc.del_flag = '0' AND rc.status = 'ACCEPTED' AND rl.line_status <> 'CANCELLED'")
    java.math.BigDecimal sumAcceptanceByExecution(@Param("companyId") Long companyId,
                                                  @Param("executionId") Long executionId);

    /**
     * 验收净额按「台账币种 × 验收期间」聚合（汇总页用）。
     *
     * <p>gad_receipt 没有币种列，币种只能取自台账视图；只统计已进入台账的执行单，
     * 口径与该期间的采购发生额同源，避免汇总页出现对不上的差额。
     */
    @Select("SELECT DATE_FORMAT(COALESCE(rc.inspected_at, rc.receipt_date), '%Y%m') AS periodKey,"
            + " v.currency_code AS currencyCode,"
            + " IFNULL(SUM(CASE WHEN rl.return_type = 'ACCEPTANCE_RETURN'"
            + "  THEN -COALESCE(rl.amount, rl.unit_price * rl.qualified_qty, 0)"
            + "  ELSE COALESCE(rl.amount, rl.unit_price * rl.qualified_qty, 0) END), 0) AS acceptanceAmount,"
            + " COUNT(1) AS rowCount"
            + " FROM gad_receipt rc"
            + " JOIN gad_receipt_line rl ON rl.receipt_id = rc.id"
            + " JOIN v_gad_purchase_ledger v ON v.company_id = rc.company_id AND v.execution_id = rc.execution_id"
            + " WHERE rc.company_id = #{companyId} AND rc.del_flag = '0' AND rc.status = 'ACCEPTED'"
            + "   AND rl.line_status <> 'CANCELLED'"
            + "   AND DATE_FORMAT(COALESCE(rc.inspected_at, rc.receipt_date), '%Y%m') >= #{startPeriod}"
            + "   AND DATE_FORMAT(COALESCE(rc.inspected_at, rc.receipt_date), '%Y%m') <= #{endPeriod}"
            + " GROUP BY periodKey, v.currency_code ORDER BY periodKey, v.currency_code")
    List<Map<String, Object>> sumAcceptanceByPeriodCurrency(@Param("companyId") Long companyId,
                                                            @Param("startPeriod") String startPeriod,
                                                            @Param("endPeriod") String endPeriod);

    /** 供应商排行：先按币种分组再排序，不得先折算再排名（02.1.9 §4.3）。 */
    @Select("SELECT supplier_id AS supplierId, MAX(supplier_name_snapshot) AS supplierName,"
            + " currency_code AS currencyCode, IFNULL(SUM(procurement_amount), 0) AS procurementAmount,"
            + " COUNT(1) AS rowCount"
            + " FROM v_gad_purchase_ledger WHERE company_id = #{companyId}"
            + " AND period_key >= #{startPeriod} AND period_key <= #{endPeriod}"
            + " GROUP BY supplier_id, currency_code"
            + " ORDER BY currency_code ASC, procurementAmount DESC LIMIT #{limit}")
    List<Map<String, Object>> rankSuppliers(@Param("companyId") Long companyId,
                                            @Param("startPeriod") String startPeriod,
                                            @Param("endPeriod") String endPeriod,
                                            @Param("limit") int limit);

    /** 采购人员维度（PR-04）。 */
    @Select("SELECT executor_id AS executorId, currency_code AS currencyCode,"
            + " IFNULL(SUM(procurement_amount), 0) AS procurementAmount, COUNT(1) AS rowCount"
            + " FROM v_gad_purchase_ledger WHERE company_id = #{companyId}"
            + " AND period_key >= #{startPeriod} AND period_key <= #{endPeriod}"
            + " GROUP BY executor_id, currency_code ORDER BY currency_code, procurementAmount DESC")
    List<Map<String, Object>> groupByExecutor(@Param("companyId") Long companyId,
                                              @Param("startPeriod") String startPeriod,
                                              @Param("endPeriod") String endPeriod);

    /** 直采 / 协议 / 转订单维度（PR-01 附列）。 */
    @Select("SELECT execution_type AS executionType, currency_code AS currencyCode,"
            + " IFNULL(SUM(procurement_amount), 0) AS procurementAmount, COUNT(1) AS rowCount"
            + " FROM v_gad_purchase_ledger WHERE company_id = #{companyId}"
            + " AND period_key >= #{startPeriod} AND period_key <= #{endPeriod}"
            + " GROUP BY execution_type, currency_code ORDER BY currency_code, execution_type")
    List<Map<String, Object>> groupByExecutionType(@Param("companyId") Long companyId,
                                                   @Param("startPeriod") String startPeriod,
                                                   @Param("endPeriod") String endPeriod);

    /**
     * 类别维度（PR-05）。
     *
     * <p>执行明细没有分类快照列，只能 join 当前 gad_item 取分类，历史分类变更无法追溯——
     * 该偏差已在交付报告中标注，待主会话补 category 快照列后改读快照。
     */
    @Select("SELECT i.category_id AS categoryId, MAX(c.category_name) AS categoryName,"
            + " ei.currency_code AS currencyCode, IFNULL(SUM(ei.amount), 0) AS procurementAmount,"
            + " IFNULL(SUM(ei.purchased_qty), 0) AS purchasedQty, COUNT(1) AS rowCount"
            + " FROM gad_purchase_execution_item ei"
            + " JOIN gad_purchase_execution e ON e.id = ei.execution_id"
            + " JOIN gad_item i ON i.id = ei.item_id"
            + " LEFT JOIN gad_item_category c ON c.id = i.category_id"
            + " WHERE ei.company_id = #{companyId} AND ei.del_flag = '0' AND e.del_flag = '0'"
            + "   AND e.status IN ('CONFIRMED','REVERSED')"
            + "   AND DATE_FORMAT(e.purchase_date, '%Y%m') >= #{startPeriod}"
            + "   AND DATE_FORMAT(e.purchase_date, '%Y%m') <= #{endPeriod}"
            + " GROUP BY i.category_id, ei.currency_code ORDER BY ei.currency_code, procurementAmount DESC")
    List<Map<String, Object>> groupByCategory(@Param("companyId") Long companyId,
                                              @Param("startPeriod") String startPeriod,
                                              @Param("endPeriod") String endPeriod);

    /** 物品维度明细（PR-03 穿透）：仍按公司收窄。 */
    @Select("SELECT ei.item_id AS itemId, ei.item_code_snapshot AS itemCode,"
            + " ei.item_name_snapshot AS itemName, ei.specification_snapshot AS specification,"
            + " ei.unit_code AS unitCode, ei.currency_code AS currencyCode,"
            + " IFNULL(SUM(ei.amount), 0) AS procurementAmount, IFNULL(SUM(ei.purchased_qty), 0) AS purchasedQty"
            + " FROM gad_purchase_execution_item ei JOIN gad_purchase_execution e ON e.id = ei.execution_id"
            + " WHERE ei.company_id = #{companyId} AND ei.del_flag = '0' AND e.del_flag = '0'"
            + "   AND e.status IN ('CONFIRMED','REVERSED')"
            + "   AND DATE_FORMAT(e.purchase_date, '%Y%m') >= #{startPeriod}"
            + "   AND DATE_FORMAT(e.purchase_date, '%Y%m') <= #{endPeriod}"
            + "   AND (#{supplierId,jdbcType=BIGINT} IS NULL OR e.supplier_id = #{supplierId,jdbcType=BIGINT})"
            + " GROUP BY ei.item_id, ei.item_code_snapshot, ei.item_name_snapshot,"
            + "   ei.specification_snapshot, ei.unit_code, ei.currency_code"
            + " ORDER BY procurementAmount DESC LIMIT #{limit}")
    List<Map<String, Object>> groupByItem(@Param("companyId") Long companyId,
                                          @Param("startPeriod") String startPeriod,
                                          @Param("endPeriod") String endPeriod,
                                          @Param("supplierId") Long supplierId,
                                          @Param("limit") int limit);

    /** 未开票笔数（按币种）：视图无发票列，反查发票登记 execution_refs。 */
    @Select("<script>"
            + "SELECT v.currency_code AS currencyCode, COUNT(1) AS rowCount FROM v_gad_purchase_ledger v"
            + " WHERE v.company_id = #{companyId}"
            + " AND v.period_key &gt;= #{startPeriod} AND v.period_key &lt;= #{endPeriod}"
            + " AND NOT EXISTS (SELECT 1 FROM gad_invoice_register i"
            + "   WHERE i.company_id = v.company_id AND i.del_flag = '0' AND i.execution_refs IS NOT NULL"
            + "   AND JSON_CONTAINS(i.execution_refs, CAST(v.execution_id AS JSON)))"
            + " GROUP BY v.currency_code ORDER BY v.currency_code"
            + "</script>")
    List<Map<String, Object>> countUninvoicedByCurrency(@Param("companyId") Long companyId,
                                                        @Param("startPeriod") String startPeriod,
                                                        @Param("endPeriod") String endPeriod);

    /** 批量取一页台账行的验收金额（避免逐行 N+1；execution_id 是 gad_receipt 列）。 */
    @Select("<script>"
            + "SELECT rc.execution_id AS executionId,"
            + " IFNULL(SUM(CASE WHEN rl.return_type = 'ACCEPTANCE_RETURN'"
            + "  THEN -COALESCE(rl.amount, rl.unit_price * rl.qualified_qty, 0)"
            + "  ELSE COALESCE(rl.amount, rl.unit_price * rl.qualified_qty, 0) END), 0) AS acceptanceAmount"
            + " FROM gad_receipt rc JOIN gad_receipt_line rl ON rl.receipt_id = rc.id"
            + " WHERE rc.company_id = #{companyId} AND rc.del_flag = '0' AND rc.status = 'ACCEPTED'"
            + "   AND rl.line_status &lt;&gt; 'CANCELLED' AND rc.execution_id IN"
            + "   <foreach collection='executionIds' item='it' open='(' separator=',' close=')'>#{it}</foreach>"
            + " GROUP BY rc.execution_id"
            + "</script>")
    List<Map<String, Object>> sumAcceptanceByExecutions(@Param("companyId") Long companyId,
                                                        @Param("executionIds") List<Long> executionIds);

    /** 期末在途（已采购未验收）：口径为累计采购净额 − 累计验收净额，按时点存量出数。 */
    @Select("SELECT IFNULL(SUM(procurement_amount), 0) FROM v_gad_purchase_ledger"
            + " WHERE company_id = #{companyId} AND period_key <= #{periodKey}")
    java.math.BigDecimal sumProcurementUpTo(@Param("companyId") Long companyId,
                                            @Param("periodKey") String periodKey);

    /** 视图行是否存在（下钻二次校验用，不带其它过滤条件）。 */
    @Select("SELECT COUNT(1) FROM v_gad_purchase_ledger WHERE company_id = #{companyId}"
            + " AND execution_id = #{executionId}")
    long countLedgerRow(@Param("companyId") Long companyId, @Param("executionId") Long executionId);
}
