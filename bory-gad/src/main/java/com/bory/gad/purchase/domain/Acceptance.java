package com.bory.gad.purchase.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 行政物品验收单（表 gad_receipt，GAD-02.1.6）。
 *
 * <p>与到货登记是两个独立对象、两套状态机：到货登记不等于验收合格
 * （02.5.3.2.4 D01 / ACC-X02），验收确认不自动生成库存流水（D14）。
 *
 * <p>状态 {@code status}（业务/审核合一，取值以库注释为准）：
 * DRAFT / SUBMITTED / ACCEPTED / REJECTED / CANCELLED。
 * {@code inbound_status} 是独立的入库维度：NOT_INBOUND / PARTIAL / COMPLETED，
 * 两列不得互相推导（02.5.3.1 C-174：审核通过 ≠ 业务生效）。
 */
@TableName("gad_receipt")
public class Acceptance implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String STATUS_DRAFT = "DRAFT";

    public static final String STATUS_SUBMITTED = "SUBMITTED";

    public static final String STATUS_ACCEPTED = "ACCEPTED";

    public static final String STATUS_REJECTED = "REJECTED";

    public static final String STATUS_CANCELLED = "CANCELLED";

    public static final String INBOUND_NOT = "NOT_INBOUND";

    public static final String INBOUND_PARTIAL = "PARTIAL";

    public static final String INBOUND_COMPLETED = "COMPLETED";

    public static final String SOURCE_PURCHASE = "PURCHASE";

    public static final String TYPE_WAREHOUSE = "WAREHOUSE";

    public static final String TYPE_DIRECT = "DIRECT_DELIVERY";

    public static final String TYPE_MIXED = "MIXED";

    public static final String REVIEW_ACCEPTED = "ACCEPTED";

    public static final String REVIEW_PARTIAL = "PARTIAL";

    public static final String REVIEW_REJECTED = "REJECTED";

    /**
     * 审核留痕 / 状态日志的业务类型（也是幂等键的业务命名空间）。
     *
     * <p>注意：本批 {@code sys_number_rule} 没有种验收发号规则（只有 GAD_ARRIVAL / GAD_STOCK_INBOUND），
     * 所以单号不能走统一编码引擎，见 {@code AcceptanceCommandServiceImpl#nextReceiptNo}。
     */
    public static final String BIZ = "GAD_ACCEPTANCE";

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("receipt_no")
    private String receiptNo;

    @TableField("receipt_date")
    private LocalDateTime receiptDate;

    @TableField("source_type")
    private String sourceType;

    @TableField("purchase_order_id")
    private Long purchaseOrderId;

    @TableField("purchase_order_no")
    private String purchaseOrderNo;

    @TableField("supplier_id")
    private Long supplierId;

    @TableField("receiver_id")
    private Long receiverId;

    @TableField("receiver_dept_id")
    private Long receiverDeptId;

    @TableField("receipt_type")
    private String receiptType;

    @TableField("arrival_id")
    private Long arrivalId;

    @TableField("task_id")
    private Long taskId;

    @TableField("execution_id")
    private Long executionId;

    @TableField("request_id")
    private Long requestId;

    @TableField("need_review")
    private String needReview;

    @TableField("reviewer_confirm_id")
    private Long reviewerConfirmId;

    @TableField("reviewer_confirm_at")
    private LocalDateTime reviewerConfirmAt;

    @TableField("status")
    private String status;

    @TableField("submitted_by")
    private Long submittedBy;

    @TableField("submitted_at")
    private LocalDateTime submittedAt;

    @TableField("inspector_id")
    private Long inspectorId;

    @TableField("inspected_at")
    private LocalDateTime inspectedAt;

    @TableField("review_result")
    private String reviewResult;

    @TableField("review_comment")
    private String reviewComment;

    @TableField("inbound_status")
    private String inboundStatus;

    @TableField("closed_flag")
    private String closedFlag;

    @TableField("total_qty")
    private BigDecimal totalQty;

    @TableField("accepted_qty")
    private BigDecimal acceptedQty;

    @TableField("rejected_qty")
    private BigDecimal rejectedQty;

    @TableField("remark")
    private String remark;

    @Version
    @TableField("version_no")
    private Integer versionNo;

    @TableField("created_by")
    private Long createdBy;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_by")
    private Long updatedBy;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    @TableLogic(value = "0", delval = "2")
    @TableField("del_flag")
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getReceiptNo() { return receiptNo; }
    public void setReceiptNo(String receiptNo) { this.receiptNo = receiptNo; }
    public LocalDateTime getReceiptDate() { return receiptDate; }
    public void setReceiptDate(LocalDateTime receiptDate) { this.receiptDate = receiptDate; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public Long getPurchaseOrderId() { return purchaseOrderId; }
    public void setPurchaseOrderId(Long purchaseOrderId) { this.purchaseOrderId = purchaseOrderId; }
    public String getPurchaseOrderNo() { return purchaseOrderNo; }
    public void setPurchaseOrderNo(String purchaseOrderNo) { this.purchaseOrderNo = purchaseOrderNo; }
    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
    public Long getReceiverId() { return receiverId; }
    public void setReceiverId(Long receiverId) { this.receiverId = receiverId; }
    public Long getReceiverDeptId() { return receiverDeptId; }
    public void setReceiverDeptId(Long receiverDeptId) { this.receiverDeptId = receiverDeptId; }
    public String getReceiptType() { return receiptType; }
    public void setReceiptType(String receiptType) { this.receiptType = receiptType; }
    public Long getArrivalId() { return arrivalId; }
    public void setArrivalId(Long arrivalId) { this.arrivalId = arrivalId; }
    public Long getTaskId() { return taskId; }
    public void setTaskId(Long taskId) { this.taskId = taskId; }
    public Long getExecutionId() { return executionId; }
    public void setExecutionId(Long executionId) { this.executionId = executionId; }
    public Long getRequestId() { return requestId; }
    public void setRequestId(Long requestId) { this.requestId = requestId; }
    public String getNeedReview() { return needReview; }
    public void setNeedReview(String needReview) { this.needReview = needReview; }
    public Long getReviewerConfirmId() { return reviewerConfirmId; }
    public void setReviewerConfirmId(Long reviewerConfirmId) { this.reviewerConfirmId = reviewerConfirmId; }
    public LocalDateTime getReviewerConfirmAt() { return reviewerConfirmAt; }
    public void setReviewerConfirmAt(LocalDateTime reviewerConfirmAt) { this.reviewerConfirmAt = reviewerConfirmAt; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Long getSubmittedBy() { return submittedBy; }
    public void setSubmittedBy(Long submittedBy) { this.submittedBy = submittedBy; }
    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime submittedAt) { this.submittedAt = submittedAt; }
    public Long getInspectorId() { return inspectorId; }
    public void setInspectorId(Long inspectorId) { this.inspectorId = inspectorId; }
    public LocalDateTime getInspectedAt() { return inspectedAt; }
    public void setInspectedAt(LocalDateTime inspectedAt) { this.inspectedAt = inspectedAt; }
    public String getReviewResult() { return reviewResult; }
    public void setReviewResult(String reviewResult) { this.reviewResult = reviewResult; }
    public String getReviewComment() { return reviewComment; }
    public void setReviewComment(String reviewComment) { this.reviewComment = reviewComment; }
    public String getInboundStatus() { return inboundStatus; }
    public void setInboundStatus(String inboundStatus) { this.inboundStatus = inboundStatus; }
    public String getClosedFlag() { return closedFlag; }
    public void setClosedFlag(String closedFlag) { this.closedFlag = closedFlag; }
    public BigDecimal getTotalQty() { return totalQty; }
    public void setTotalQty(BigDecimal totalQty) { this.totalQty = totalQty; }
    public BigDecimal getAcceptedQty() { return acceptedQty; }
    public void setAcceptedQty(BigDecimal acceptedQty) { this.acceptedQty = acceptedQty; }
    public BigDecimal getRejectedQty() { return rejectedQty; }
    public void setRejectedQty(BigDecimal rejectedQty) { this.rejectedQty = rejectedQty; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Integer getVersionNo() { return versionNo; }
    public void setVersionNo(Integer versionNo) { this.versionNo = versionNo; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public Long getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(Long updatedBy) { this.updatedBy = updatedBy; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
