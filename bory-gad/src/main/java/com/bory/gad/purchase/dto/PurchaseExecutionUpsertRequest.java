package com.bory.gad.purchase.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * 采购执行单建/改请求（GAD-02.1.5）。
 *
 * <p>执行金额由服务端按明细汇总（Σ 行金额），不接受前端总价；
 * 直采授权与拆分检测在服务端提交时执行，结论写 split_check_note。
 */
public class PurchaseExecutionUpsertRequest {

    private Long id;

    private Long companyId;

    /** 乐观锁版本 */
    private Integer version;

    private Long taskId;

    /** DIRECT/AGREEMENT/ORDER */
    private String executionType;

    /** DIRECT 授权依据：ROLE_LIMIT/CATEGORY_LIMIT/AMOUNT_LIMIT/CONTRACT */
    private String authorizationBasis;

    private Long supplierId;

    /** 供应商名称快照（可选，服务端尽量从主档回填） */
    private String supplierNameSnapshot;

    /** 经办人（缺省取当前登录人） */
    private Long executorId;

    /** yyyy-MM-dd，缺省取当日 */
    private String purchaseDate;

    /** 税额（可空：缺失保持 NULL，不得写 0） */
    private BigDecimal taxAmount;

    private String currencyCode;

    private List<String> attachmentRefs;

    private String remark;

    private List<PurchaseExecutionItemInput> items;

    /** 退回/取消/冲销原因（动作复用） */
    private String reason;

    /** 关联采购订单号（link 动作复用） */
    private String poRefNo;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public Long getTaskId() { return taskId; }
    public void setTaskId(Long taskId) { this.taskId = taskId; }
    public String getExecutionType() { return executionType; }
    public void setExecutionType(String executionType) { this.executionType = executionType; }
    public String getAuthorizationBasis() { return authorizationBasis; }
    public void setAuthorizationBasis(String authorizationBasis) { this.authorizationBasis = authorizationBasis; }
    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
    public String getSupplierNameSnapshot() { return supplierNameSnapshot; }
    public void setSupplierNameSnapshot(String supplierNameSnapshot) { this.supplierNameSnapshot = supplierNameSnapshot; }
    public Long getExecutorId() { return executorId; }
    public void setExecutorId(Long executorId) { this.executorId = executorId; }
    public String getPurchaseDate() { return purchaseDate; }
    public void setPurchaseDate(String purchaseDate) { this.purchaseDate = purchaseDate; }
    public BigDecimal getTaxAmount() { return taxAmount; }
    public void setTaxAmount(BigDecimal taxAmount) { this.taxAmount = taxAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public List<String> getAttachmentRefs() { return attachmentRefs; }
    public void setAttachmentRefs(List<String> attachmentRefs) { this.attachmentRefs = attachmentRefs; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public List<PurchaseExecutionItemInput> getItems() { return items; }
    public void setItems(List<PurchaseExecutionItemInput> items) { this.items = items; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getPoRefNo() { return poRefNo; }
    public void setPoRefNo(String poRefNo) { this.poRefNo = poRefNo; }
}
