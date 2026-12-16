package com.bory.gad.purchase.vo;

import java.util.List;

/**
 * 采购台账行出参（视图 v_gad_purchase_ledger + 服务端补齐的验收 / 发票列）。
 *
 * <p>四类金额分列给出，缺失一律 null 不填 0（裁决 2）：0 是「财务确认没有钱」，
 * null 是「这个口径还没同步」，前端渲染成「—」，混用会误导对账。
 * ID 一律 String，雪花 ID 超 JS 安全整数。
 */
public class PurchaseLedgerVO {

    /** 台账行主键 = 执行单 ID（视图无独立主键）。 */
    private String id;

    private String executionId;

    private String companyId;

    private String requestId;

    private String taskId;

    private String executionNo;

    private String supplierId;

    private String supplierName;

    private String executorId;

    private String executorName;

    /** yyyy-MM-dd。 */
    private String purchaseDate;

    /** yyyyMM。 */
    private String periodKey;

    private String currencyCode;

    /** 采购发生额（含冲销负数后的净额，裁决 1）。 */
    private String procurementAmount;

    /** 验收金额：无验收单时为 null。 */
    private String acceptanceAmount;

    /** 发票登记金额：未开票为 null。 */
    private String invoiceAmount;

    /** 付款金额：财务未同步为 null，本模块不自行推算。 */
    private String paymentAmount;

    private String amountBasis;

    private String executionType;

    private String poRefNo;

    /** 已确认未开票等口径提示。 */
    private String invoiceStatus;

    /** 该行是否落在已结账期间（含预结）。 */
    private Boolean periodClosed;

    private List<String> availableActions;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getExecutionId() { return executionId; }
    public void setExecutionId(String executionId) { this.executionId = executionId; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getRequestId() { return requestId; }
    public void setRequestId(String requestId) { this.requestId = requestId; }
    public String getTaskId() { return taskId; }
    public void setTaskId(String taskId) { this.taskId = taskId; }
    public String getExecutionNo() { return executionNo; }
    public void setExecutionNo(String executionNo) { this.executionNo = executionNo; }
    public String getSupplierId() { return supplierId; }
    public void setSupplierId(String supplierId) { this.supplierId = supplierId; }
    public String getSupplierName() { return supplierName; }
    public void setSupplierName(String supplierName) { this.supplierName = supplierName; }
    public String getExecutorId() { return executorId; }
    public void setExecutorId(String executorId) { this.executorId = executorId; }
    public String getExecutorName() { return executorName; }
    public void setExecutorName(String executorName) { this.executorName = executorName; }
    public String getPurchaseDate() { return purchaseDate; }
    public void setPurchaseDate(String purchaseDate) { this.purchaseDate = purchaseDate; }
    public String getPeriodKey() { return periodKey; }
    public void setPeriodKey(String periodKey) { this.periodKey = periodKey; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getProcurementAmount() { return procurementAmount; }
    public void setProcurementAmount(String procurementAmount) { this.procurementAmount = procurementAmount; }
    public String getAcceptanceAmount() { return acceptanceAmount; }
    public void setAcceptanceAmount(String acceptanceAmount) { this.acceptanceAmount = acceptanceAmount; }
    public String getInvoiceAmount() { return invoiceAmount; }
    public void setInvoiceAmount(String invoiceAmount) { this.invoiceAmount = invoiceAmount; }
    public String getPaymentAmount() { return paymentAmount; }
    public void setPaymentAmount(String paymentAmount) { this.paymentAmount = paymentAmount; }
    public String getAmountBasis() { return amountBasis; }
    public void setAmountBasis(String amountBasis) { this.amountBasis = amountBasis; }
    public String getExecutionType() { return executionType; }
    public void setExecutionType(String executionType) { this.executionType = executionType; }
    public String getPoRefNo() { return poRefNo; }
    public void setPoRefNo(String poRefNo) { this.poRefNo = poRefNo; }
    public String getInvoiceStatus() { return invoiceStatus; }
    public void setInvoiceStatus(String invoiceStatus) { this.invoiceStatus = invoiceStatus; }
    public Boolean getPeriodClosed() { return periodClosed; }
    public void setPeriodClosed(Boolean periodClosed) { this.periodClosed = periodClosed; }
    public List<String> getAvailableActions() { return availableActions; }
    public void setAvailableActions(List<String> availableActions) { this.availableActions = availableActions; }
}
