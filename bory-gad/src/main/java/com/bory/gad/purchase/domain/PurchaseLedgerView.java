package com.bory.gad.purchase.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 采购台账视图只读投影（视图 v_gad_purchase_ledger，GAD-02.1.8 M1）。
 *
 * <p>台账不建物理表：四类金额各自来源不同、各自会变，落表就会出现「台账与来源不一致」。
 * 因此本实体只用于查询，禁止任何 insert/update/deleteById —— 写台账的接口不存在。
 * 视图主键取执行单 ID（一行一笔已确认/已冲销执行）。
 */
@TableName("v_gad_purchase_ledger")
public class PurchaseLedgerView implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "execution_id", type = IdType.INPUT)
    private Long executionId;

    @TableField("company_id")
    private Long companyId;

    @TableField("request_id")
    private Long requestId;

    @TableField("execution_no")
    private String executionNo;

    @TableField("task_id")
    private Long taskId;

    @TableField("supplier_id")
    private Long supplierId;

    @TableField("supplier_name_snapshot")
    private String supplierNameSnapshot;

    @TableField("executor_id")
    private Long executorId;

    @TableField("purchase_date")
    private LocalDate purchaseDate;

    /** 期间归属 yyyyMM（按采购发生日） */
    @TableField("period_key")
    private String periodKey;

    @TableField("currency_code")
    private String currencyCode;

    @TableField("procurement_amount")
    private BigDecimal procurementAmount;

    /** 验收金额：视图预留为 NULL，由服务层按验收事实补齐。 */
    @TableField("acceptance_amount")
    private BigDecimal acceptanceAmount;

    /** 发票金额：视图预留为 NULL，由服务层按发票登记补齐。 */
    @TableField("invoice_amount")
    private BigDecimal invoiceAmount;

    /** 付款金额：财务未回传时保持 NULL，不得写 0。 */
    @TableField("payment_amount")
    private BigDecimal paymentAmount;

    @TableField("amount_basis")
    private String amountBasis;

    @TableField("execution_type")
    private String executionType;

    @TableField("po_ref_no")
    private String poRefNo;

    public Long getExecutionId() { return executionId; }
    public void setExecutionId(Long executionId) { this.executionId = executionId; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getRequestId() { return requestId; }
    public void setRequestId(Long requestId) { this.requestId = requestId; }
    public String getExecutionNo() { return executionNo; }
    public void setExecutionNo(String executionNo) { this.executionNo = executionNo; }
    public Long getTaskId() { return taskId; }
    public void setTaskId(Long taskId) { this.taskId = taskId; }
    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
    public String getSupplierNameSnapshot() { return supplierNameSnapshot; }
    public void setSupplierNameSnapshot(String supplierNameSnapshot) { this.supplierNameSnapshot = supplierNameSnapshot; }
    public Long getExecutorId() { return executorId; }
    public void setExecutorId(Long executorId) { this.executorId = executorId; }
    public LocalDate getPurchaseDate() { return purchaseDate; }
    public void setPurchaseDate(LocalDate purchaseDate) { this.purchaseDate = purchaseDate; }
    public String getPeriodKey() { return periodKey; }
    public void setPeriodKey(String periodKey) { this.periodKey = periodKey; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public BigDecimal getProcurementAmount() { return procurementAmount; }
    public void setProcurementAmount(BigDecimal procurementAmount) { this.procurementAmount = procurementAmount; }
    public BigDecimal getAcceptanceAmount() { return acceptanceAmount; }
    public void setAcceptanceAmount(BigDecimal acceptanceAmount) { this.acceptanceAmount = acceptanceAmount; }
    public BigDecimal getInvoiceAmount() { return invoiceAmount; }
    public void setInvoiceAmount(BigDecimal invoiceAmount) { this.invoiceAmount = invoiceAmount; }
    public BigDecimal getPaymentAmount() { return paymentAmount; }
    public void setPaymentAmount(BigDecimal paymentAmount) { this.paymentAmount = paymentAmount; }
    public String getAmountBasis() { return amountBasis; }
    public void setAmountBasis(String amountBasis) { this.amountBasis = amountBasis; }
    public String getExecutionType() { return executionType; }
    public void setExecutionType(String executionType) { this.executionType = executionType; }
    public String getPoRefNo() { return poRefNo; }
    public void setPoRefNo(String poRefNo) { this.poRefNo = poRefNo; }
}
