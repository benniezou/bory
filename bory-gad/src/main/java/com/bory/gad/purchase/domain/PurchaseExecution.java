package com.bory.gad.purchase.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 采购执行记录（表 gad_purchase_execution，GAD-02.1.5）。
 *
 * <p>金额链第一环（采购金额）在此落库：{@code amount} 含税、采购单位口径；
 * 验收/发票/付款金额分列在他表，各存不混算，财务缺失保持 NULL 不写 0。
 * {@code REVERSED} 为红冲单（reversal_of_id 指向原单、金额为负数），
 * 已确认执行净额 = Σ(CONFIRMED) + Σ(REVERSED 负数)，不再重复减退库。
 */
@TableName("gad_purchase_execution")
public class PurchaseExecution implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String STATUS_DRAFT = "DRAFT";

    public static final String STATUS_SUBMITTED = "SUBMITTED";

    public static final String STATUS_CONFIRMED = "CONFIRMED";

    public static final String STATUS_CANCELLED = "CANCELLED";

    public static final String STATUS_REVERSED = "REVERSED";

    public static final String TYPE_DIRECT = "DIRECT";

    public static final String TYPE_AGREEMENT = "AGREEMENT";

    public static final String TYPE_ORDER = "ORDER";

    public static final String AUTH_ROLE_LIMIT = "ROLE_LIMIT";

    public static final String AUTH_CATEGORY_LIMIT = "CATEGORY_LIMIT";

    public static final String AUTH_AMOUNT_LIMIT = "AMOUNT_LIMIT";

    public static final String AUTH_CONTRACT = "CONTRACT";

    public static final String PO_NOT_APPLICABLE = "NOT_APPLICABLE";

    public static final String PO_PENDING = "PENDING";

    public static final String PO_SYNCED = "SYNCED";

    public static final String PO_FAILED = "FAILED";

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("execution_no")
    private String executionNo;

    @TableField("task_id")
    private Long taskId;

    @TableField("task_no_snapshot")
    private String taskNoSnapshot;

    @TableField("request_id")
    private Long requestId;

    @TableField("execution_type")
    private String executionType;

    @TableField("authorization_basis")
    private String authorizationBasis;

    @TableField("supplier_id")
    private Long supplierId;

    @TableField("supplier_name_snapshot")
    private String supplierNameSnapshot;

    @TableField("executor_id")
    private Long executorId;

    @TableField("purchase_date")
    private LocalDate purchaseDate;

    @TableField("amount")
    private BigDecimal amount;

    @TableField("tax_amount")
    private BigDecimal taxAmount;

    @TableField("currency_code")
    private String currencyCode;

    @TableField("status")
    private String status;

    @TableField("po_sync_status")
    private String poSyncStatus;

    @TableField("po_ref_no")
    private String poRefNo;

    @TableField("confirmed_by")
    private Long confirmedBy;

    @TableField("confirmed_at")
    private LocalDateTime confirmedAt;

    @TableField("reject_reason")
    private String rejectReason;

    @TableField("reversal_of_id")
    private Long reversalOfId;

    @TableField("reverse_reason")
    private String reverseReason;

    @TableField("split_check_note")
    private String splitCheckNote;

    @TableField("attachment_refs")
    private String attachmentRefs;

    @TableField("remark")
    private String remark;

    @TableField("created_by")
    private Long createdBy;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_by")
    private Long updatedBy;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    @Version
    @TableField("version_no")
    private Integer versionNo;

    @TableLogic(value = "0", delval = "2")
    @TableField("del_flag")
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getExecutionNo() { return executionNo; }
    public void setExecutionNo(String executionNo) { this.executionNo = executionNo; }
    public Long getTaskId() { return taskId; }
    public void setTaskId(Long taskId) { this.taskId = taskId; }
    public String getTaskNoSnapshot() { return taskNoSnapshot; }
    public void setTaskNoSnapshot(String taskNoSnapshot) { this.taskNoSnapshot = taskNoSnapshot; }
    public Long getRequestId() { return requestId; }
    public void setRequestId(Long requestId) { this.requestId = requestId; }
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
    public LocalDate getPurchaseDate() { return purchaseDate; }
    public void setPurchaseDate(LocalDate purchaseDate) { this.purchaseDate = purchaseDate; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public BigDecimal getTaxAmount() { return taxAmount; }
    public void setTaxAmount(BigDecimal taxAmount) { this.taxAmount = taxAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getPoSyncStatus() { return poSyncStatus; }
    public void setPoSyncStatus(String poSyncStatus) { this.poSyncStatus = poSyncStatus; }
    public String getPoRefNo() { return poRefNo; }
    public void setPoRefNo(String poRefNo) { this.poRefNo = poRefNo; }
    public Long getConfirmedBy() { return confirmedBy; }
    public void setConfirmedBy(Long confirmedBy) { this.confirmedBy = confirmedBy; }
    public LocalDateTime getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(LocalDateTime confirmedAt) { this.confirmedAt = confirmedAt; }
    public String getRejectReason() { return rejectReason; }
    public void setRejectReason(String rejectReason) { this.rejectReason = rejectReason; }
    public Long getReversalOfId() { return reversalOfId; }
    public void setReversalOfId(Long reversalOfId) { this.reversalOfId = reversalOfId; }
    public String getReverseReason() { return reverseReason; }
    public void setReverseReason(String reverseReason) { this.reverseReason = reverseReason; }
    public String getSplitCheckNote() { return splitCheckNote; }
    public void setSplitCheckNote(String splitCheckNote) { this.splitCheckNote = splitCheckNote; }
    public String getAttachmentRefs() { return attachmentRefs; }
    public void setAttachmentRefs(String attachmentRefs) { this.attachmentRefs = attachmentRefs; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public Long getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(Long updatedBy) { this.updatedBy = updatedBy; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public Integer getVersionNo() { return versionNo; }
    public void setVersionNo(Integer versionNo) { this.versionNo = versionNo; }
    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
