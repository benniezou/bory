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
 * 月度结账批次（表 gad_month_close，GAD-02.1.8 §8、§9、§12）。
 *
 * <p>两轨分列：{@code status} 是审核轨（DRAFT/SUBMITTED/REVIEWED/REJECTED），
 * {@code close_state} 是批次生命周期（PROVISIONAL/FINAL/SUPERSEDED/CANCELLED）。
 * 重新结账不覆盖历史：新批次取代旧批次，旧批次置 SUPERSEDED 并写 {@code supersededById}。
 *
 * <p>本表没有 created_by / created_at 列，审计靠 submitted_by / reviewed_by 与状态日志。
 */
@TableName("gad_month_close")
public class MonthClose implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("close_no")
    private String closeNo;

    /** 结账期间 yyyyMM */
    @TableField("period_key")
    private String periodKey;

    /** PROVISIONAL 预结账 / FINAL 正式结账（建批次时的意图） */
    @TableField("batch_type")
    private String batchType;

    /** 审核轨：DRAFT/SUBMITTED/REVIEWED/REJECTED */
    @TableField("status")
    private String status;

    /** 批次生命周期：PROVISIONAL/FINAL/SUPERSEDED/CANCELLED */
    @TableField("close_state")
    private String closeState;

    @TableField("procurement_amount")
    private BigDecimal procurementAmount;

    @TableField("acceptance_amount")
    private BigDecimal acceptanceAmount;

    @TableField("invoice_amount")
    private BigDecimal invoiceAmount;

    /** 财务未回传时为 NULL（缺失 ≠ 0）。 */
    @TableField("payment_amount")
    private BigDecimal paymentAmount;

    @TableField("diff_amount")
    private BigDecimal diffAmount;

    @TableField("currency_code")
    private String currencyCode;

    @TableField("data_missing_flags")
    private String dataMissingFlags;

    @TableField("data_as_of")
    private LocalDateTime dataAsOf;

    @TableField("submitted_by")
    private Long submittedBy;

    @TableField("submitted_at")
    private LocalDateTime submittedAt;

    @TableField("reviewed_by")
    private Long reviewedBy;

    @TableField("reviewed_at")
    private LocalDateTime reviewedAt;

    @TableField("review_opinion")
    private String reviewOpinion;

    @TableField("reopened_by")
    private Long reopenedBy;

    @TableField("reopened_at")
    private LocalDateTime reopenedAt;

    @TableField("reopen_reason")
    private String reopenReason;

    @TableField("superseded_by_id")
    private Long supersededById;

    @Version
    @TableField("version_no")
    private Integer versionNo;

    @TableLogic(value = "0", delval = "2")
    @TableField("del_flag")
    private String delFlag;

    @TableField("remark")
    private String remark;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getCloseNo() { return closeNo; }
    public void setCloseNo(String closeNo) { this.closeNo = closeNo; }
    public String getPeriodKey() { return periodKey; }
    public void setPeriodKey(String periodKey) { this.periodKey = periodKey; }
    public String getBatchType() { return batchType; }
    public void setBatchType(String batchType) { this.batchType = batchType; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getCloseState() { return closeState; }
    public void setCloseState(String closeState) { this.closeState = closeState; }
    public BigDecimal getProcurementAmount() { return procurementAmount; }
    public void setProcurementAmount(BigDecimal procurementAmount) { this.procurementAmount = procurementAmount; }
    public BigDecimal getAcceptanceAmount() { return acceptanceAmount; }
    public void setAcceptanceAmount(BigDecimal acceptanceAmount) { this.acceptanceAmount = acceptanceAmount; }
    public BigDecimal getInvoiceAmount() { return invoiceAmount; }
    public void setInvoiceAmount(BigDecimal invoiceAmount) { this.invoiceAmount = invoiceAmount; }
    public BigDecimal getPaymentAmount() { return paymentAmount; }
    public void setPaymentAmount(BigDecimal paymentAmount) { this.paymentAmount = paymentAmount; }
    public BigDecimal getDiffAmount() { return diffAmount; }
    public void setDiffAmount(BigDecimal diffAmount) { this.diffAmount = diffAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getDataMissingFlags() { return dataMissingFlags; }
    public void setDataMissingFlags(String dataMissingFlags) { this.dataMissingFlags = dataMissingFlags; }
    public LocalDateTime getDataAsOf() { return dataAsOf; }
    public void setDataAsOf(LocalDateTime dataAsOf) { this.dataAsOf = dataAsOf; }
    public Long getSubmittedBy() { return submittedBy; }
    public void setSubmittedBy(Long submittedBy) { this.submittedBy = submittedBy; }
    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime submittedAt) { this.submittedAt = submittedAt; }
    public Long getReviewedBy() { return reviewedBy; }
    public void setReviewedBy(Long reviewedBy) { this.reviewedBy = reviewedBy; }
    public LocalDateTime getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(LocalDateTime reviewedAt) { this.reviewedAt = reviewedAt; }
    public String getReviewOpinion() { return reviewOpinion; }
    public void setReviewOpinion(String reviewOpinion) { this.reviewOpinion = reviewOpinion; }
    public Long getReopenedBy() { return reopenedBy; }
    public void setReopenedBy(Long reopenedBy) { this.reopenedBy = reopenedBy; }
    public LocalDateTime getReopenedAt() { return reopenedAt; }
    public void setReopenedAt(LocalDateTime reopenedAt) { this.reopenedAt = reopenedAt; }
    public String getReopenReason() { return reopenReason; }
    public void setReopenReason(String reopenReason) { this.reopenReason = reopenReason; }
    public Long getSupersededById() { return supersededById; }
    public void setSupersededById(Long supersededById) { this.supersededById = supersededById; }
    public Integer getVersionNo() { return versionNo; }
    public void setVersionNo(Integer versionNo) { this.versionNo = versionNo; }
    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
