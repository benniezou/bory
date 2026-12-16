package com.bory.gad.purchase.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.purchase.domain.InvoiceRegister;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Mapper
public interface InvoiceRegisterMapper extends BaseMapper<InvoiceRegister> {

    /** 去重键 (supplier_id, invoice_no, invoice_date)：命中即拒绝重复登记（02.1.8 §7 / AC8-E05）。 */
    @Select("SELECT * FROM gad_invoice_register WHERE company_id = #{companyId} AND supplier_id = #{supplierId}"
            + " AND invoice_no = #{invoiceNo} AND invoice_date = #{invoiceDate} AND del_flag = '0' LIMIT 1")
    InvoiceRegister selectByDedupeKey(@Param("companyId") Long companyId, @Param("supplierId") Long supplierId,
                                      @Param("invoiceNo") String invoiceNo,
                                      @Param("invoiceDate") LocalDate invoiceDate);

    /** 同票号不同开票日：允许登记但标疑似重复，交人工确认保留哪条。 */
    @Select("SELECT * FROM gad_invoice_register WHERE company_id = #{companyId} AND supplier_id = #{supplierId}"
            + " AND invoice_no = #{invoiceNo} AND invoice_date <> #{invoiceDate} AND del_flag = '0'"
            + " ORDER BY invoice_date LIMIT 5")
    List<InvoiceRegister> selectSameInvoiceNo(@Param("companyId") Long companyId,
                                             @Param("supplierId") Long supplierId,
                                             @Param("invoiceNo") String invoiceNo,
                                             @Param("invoiceDate") LocalDate invoiceDate);

    /** 期间发票合计（月结、PR-01 用）：按币种分组，跨币种不相加。 */
    @Select("SELECT currency_code AS currencyCode, IFNULL(SUM(amount), 0) AS invoiceAmount,"
            + " IFNULL(SUM(tax_amount), 0) AS taxAmount, COUNT(1) AS rowCount"
            + " FROM gad_invoice_register WHERE company_id = #{companyId} AND del_flag = '0'"
            + " AND DATE_FORMAT(invoice_date, '%Y%m') = #{periodKey}"
            + " GROUP BY currency_code ORDER BY currency_code")
    List<Map<String, Object>> sumByPeriod(@Param("companyId") Long companyId,
                                          @Param("periodKey") String periodKey);

    /** 区间发票合计（报表用）。 */
    @Select("SELECT currency_code AS currencyCode, IFNULL(SUM(amount), 0) AS invoiceAmount, COUNT(1) AS rowCount"
            + " FROM gad_invoice_register WHERE company_id = #{companyId} AND del_flag = '0'"
            + " AND DATE_FORMAT(invoice_date, '%Y%m') >= #{startPeriod}"
            + " AND DATE_FORMAT(invoice_date, '%Y%m') <= #{endPeriod}"
            + " GROUP BY currency_code ORDER BY currency_code")
    List<Map<String, Object>> sumByPeriodRange(@Param("companyId") Long companyId,
                                               @Param("startPeriod") String startPeriod,
                                               @Param("endPeriod") String endPeriod);

    /** 供应商维度发票合计（PR-02 / PR-07 / PR-08）。 */
    @Select("SELECT supplier_id AS supplierId, currency_code AS currencyCode,"
            + " IFNULL(SUM(amount), 0) AS invoiceAmount, COUNT(1) AS rowCount"
            + " FROM gad_invoice_register WHERE company_id = #{companyId} AND del_flag = '0'"
            + " AND DATE_FORMAT(invoice_date, '%Y%m') >= #{startPeriod}"
            + " AND DATE_FORMAT(invoice_date, '%Y%m') <= #{endPeriod}"
            + " AND (#{supplierId,jdbcType=BIGINT} IS NULL OR supplier_id = #{supplierId,jdbcType=BIGINT})"
            + " GROUP BY supplier_id, currency_code ORDER BY supplier_id")
    List<Map<String, Object>> sumBySupplier(@Param("companyId") Long companyId,
                                            @Param("startPeriod") String startPeriod,
                                            @Param("endPeriod") String endPeriod,
                                            @Param("supplierId") Long supplierId);

    /** 按执行单集合汇总已登记发票金额（台账补齐发票列，JSON 数组包含判定）。 */
    @Select("SELECT IFNULL(SUM(amount), 0) FROM gad_invoice_register"
            + " WHERE company_id = #{companyId} AND del_flag = '0'"
            + " AND execution_refs IS NOT NULL AND JSON_CONTAINS(execution_refs, CAST(#{executionId} AS JSON))")
    BigDecimal sumAmountByExecution(@Param("companyId") Long companyId,
                                    @Param("executionId") Long executionId);

    /** 区间内带执行单关联的发票（台账批量补齐发票列，避免逐行 N+1；refs 在服务端按 JSON 展开）。 */
    @Select("SELECT id, supplier_id, invoice_no, execution_refs, amount, currency_code"
            + " FROM gad_invoice_register WHERE company_id = #{companyId} AND del_flag = '0'"
            + " AND execution_refs IS NOT NULL"
            + " AND DATE_FORMAT(invoice_date, '%Y%m') >= #{startPeriod}"
            + " AND DATE_FORMAT(invoice_date, '%Y%m') <= #{endPeriod}")
    List<InvoiceRegister> selectRefsInRange(@Param("companyId") Long companyId,
                                            @Param("startPeriod") String startPeriod,
                                            @Param("endPeriod") String endPeriod);

    /** 该执行单已关联的发票张数（未开票口径判定）。 */
    @Select("SELECT COUNT(1) FROM gad_invoice_register WHERE company_id = #{companyId} AND del_flag = '0'"
            + " AND execution_refs IS NOT NULL AND JSON_CONTAINS(execution_refs, CAST(#{executionId} AS JSON))")
    long countByExecution(@Param("companyId") Long companyId, @Param("executionId") Long executionId);
}
