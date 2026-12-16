package com.bory.gad.purchase.vo;

import java.util.Map;

/** 结账快照行出参（冻结当时的多维金额，报表与追溯只认快照不认现值）。 */
public class MonthCloseSnapshotVO {

    private String id;

    private String closeId;

    private String periodKey;

    /** LEDGER_SUMMARY / DIMENSION / SUPPLIER / ITEM / CATEGORY。 */
    private String snapshotType;

    /** 维度键值（供应商 / 人员 / 类别 / 物品），服务端已解析。 */
    private Map<String, Object> dimension;

    private String procurementAmount;

    private String acceptanceAmount;

    private String invoiceAmount;

    private String paymentAmount;

    private Integer rowCount;

    private String createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCloseId() { return closeId; }
    public void setCloseId(String closeId) { this.closeId = closeId; }
    public String getPeriodKey() { return periodKey; }
    public void setPeriodKey(String periodKey) { this.periodKey = periodKey; }
    public String getSnapshotType() { return snapshotType; }
    public void setSnapshotType(String snapshotType) { this.snapshotType = snapshotType; }
    public Map<String, Object> getDimension() { return dimension; }
    public void setDimension(Map<String, Object> dimension) { this.dimension = dimension; }
    public String getProcurementAmount() { return procurementAmount; }
    public void setProcurementAmount(String procurementAmount) { this.procurementAmount = procurementAmount; }
    public String getAcceptanceAmount() { return acceptanceAmount; }
    public void setAcceptanceAmount(String acceptanceAmount) { this.acceptanceAmount = acceptanceAmount; }
    public String getInvoiceAmount() { return invoiceAmount; }
    public void setInvoiceAmount(String invoiceAmount) { this.invoiceAmount = invoiceAmount; }
    public String getPaymentAmount() { return paymentAmount; }
    public void setPaymentAmount(String paymentAmount) { this.paymentAmount = paymentAmount; }
    public Integer getRowCount() { return rowCount; }
    public void setRowCount(Integer rowCount) { this.rowCount = rowCount; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
