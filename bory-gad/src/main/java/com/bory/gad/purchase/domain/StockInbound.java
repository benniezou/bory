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
 * 行政物品入库单（表 gad_stock_inbound，GAD-02.1.7 §5 / 02.5.3.2.5）。
 *
 * <p>两维分列（02.5.3.1 C-174）：{@code review_status} 是审核维度
 * （NOT_REQUIRED/PENDING/APPROVED/REJECTED），{@code status} 是业务维度
 * （DRAFT/CONFIRMED/CANCELLED/REVERSED）。<b>确认（= 过账）时两维在同一事务里一起推进</b>，
 * 库里不存在「已审核未生效」的可观测区间（R3）。
 *
 * <p>本表没有 created_by / updated_by：提交人口径落在 {@code operator_id}，
 * 自审禁止按 {@code operator_id} 比对当前登录人。
 *
 * <p>{@code uk_gad_stock_inbound_receipt(company_id, receipt_id)}：一张验收单对应一张入库单，
 * 分批入库 = 多张验收单，不是一张入库单的部分过账（02.5.3.2.5 C-221）。
 */
@TableName("gad_stock_inbound")
public class StockInbound implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String STATUS_DRAFT = "DRAFT";

    public static final String STATUS_CONFIRMED = "CONFIRMED";

    public static final String STATUS_CANCELLED = "CANCELLED";

    public static final String STATUS_REVERSED = "REVERSED";

    public static final String REVIEW_NOT_REQUIRED = "NOT_REQUIRED";

    public static final String REVIEW_PENDING = "PENDING";

    public static final String REVIEW_APPROVED = "APPROVED";

    public static final String REVIEW_REJECTED = "REJECTED";

    public static final String NUMBER_BUSINESS_TYPE = "GAD_STOCK_INBOUND";

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("inbound_no")
    private String inboundNo;

    @TableField("receipt_id")
    private Long receiptId;

    @TableField("acceptance_id")
    private Long acceptanceId;

    @TableField("task_id")
    private Long taskId;

    @TableField("request_id")
    private Long requestId;

    @TableField("review_status")
    private String reviewStatus;

    @TableField("reviewer_id")
    private Long reviewerId;

    @TableField("reviewed_at")
    private LocalDateTime reviewedAt;

    @TableField("inbound_date")
    private LocalDateTime inboundDate;

    @TableField("status")
    private String status;

    @TableField("operator_id")
    private Long operatorId;

    @TableField("confirmed_by")
    private Long confirmedBy;

    @TableField("confirmed_at")
    private LocalDateTime confirmedAt;

    @TableField("total_qty")
    private BigDecimal totalQty;

    @TableField("remark")
    private String remark;

    @Version
    @TableField("version_no")
    private Integer versionNo;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableLogic(value = "0", delval = "2")
    @TableField("del_flag")
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getInboundNo() { return inboundNo; }
    public void setInboundNo(String inboundNo) { this.inboundNo = inboundNo; }
    public Long getReceiptId() { return receiptId; }
    public void setReceiptId(Long receiptId) { this.receiptId = receiptId; }
    public Long getAcceptanceId() { return acceptanceId; }
    public void setAcceptanceId(Long acceptanceId) { this.acceptanceId = acceptanceId; }
    public Long getTaskId() { return taskId; }
    public void setTaskId(Long taskId) { this.taskId = taskId; }
    public Long getRequestId() { return requestId; }
    public void setRequestId(Long requestId) { this.requestId = requestId; }
    public String getReviewStatus() { return reviewStatus; }
    public void setReviewStatus(String reviewStatus) { this.reviewStatus = reviewStatus; }
    public Long getReviewerId() { return reviewerId; }
    public void setReviewerId(Long reviewerId) { this.reviewerId = reviewerId; }
    public LocalDateTime getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(LocalDateTime reviewedAt) { this.reviewedAt = reviewedAt; }
    public LocalDateTime getInboundDate() { return inboundDate; }
    public void setInboundDate(LocalDateTime inboundDate) { this.inboundDate = inboundDate; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Long getOperatorId() { return operatorId; }
    public void setOperatorId(Long operatorId) { this.operatorId = operatorId; }
    public Long getConfirmedBy() { return confirmedBy; }
    public void setConfirmedBy(Long confirmedBy) { this.confirmedBy = confirmedBy; }
    public LocalDateTime getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(LocalDateTime confirmedAt) { this.confirmedAt = confirmedAt; }
    public BigDecimal getTotalQty() { return totalQty; }
    public void setTotalQty(BigDecimal totalQty) { this.totalQty = totalQty; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Integer getVersionNo() { return versionNo; }
    public void setVersionNo(Integer versionNo) { this.versionNo = versionNo; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
