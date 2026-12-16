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
 * 对账差异（表 gad_reconciliation_diff，GAD-02.1.8 §11）。
 *
 * <p>差异必须有身份：编号、首次期间、当前滚动期间、已滚动期数。
 * 未关闭差异按期结转（{@code status=CARRY_FORWARD}、{@code carry_periods+1}），
 * 连续超过 3 期未结触发升级（{@code status=ESCALATED} + {@code escalatedAt}）。
 *
 * <p>财务侧金额缺失记 NULL，不记 0（缺失 ≠ 无差异）。
 */
@TableName("gad_reconciliation_diff")
public class ReconciliationDiff implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("diff_no")
    private String diffNo;

    /** 首次发现期间 yyyyMM */
    @TableField("period_key")
    private String periodKey;

    /** 当前滚动期间 yyyyMM */
    @TableField("current_period_key")
    private String currentPeriodKey;

    /** PROCUREMENT_VS_ACCEPTANCE / ACCEPTANCE_VS_INVOICE / INVOICE_VS_PAYMENT / EXECUTION_MISSING */
    @TableField("diff_type")
    private String diffType;

    @TableField("dimension_json")
    private String dimensionJson;

    @TableField("source_business_type")
    private String sourceBusinessType;

    @TableField("source_business_id")
    private Long sourceBusinessId;

    @TableField("left_amount")
    private BigDecimal leftAmount;

    /** 财务侧金额，缺失为 NULL */
    @TableField("right_amount")
    private BigDecimal rightAmount;

    @TableField("diff_amount")
    private BigDecimal diffAmount;

    @TableField("currency_code")
    private String currencyCode;

    /** OPEN / CARRY_FORWARD / PROCESSING / CLOSED / ESCALATED */
    @TableField("status")
    private String status;

    @TableField("carry_periods")
    private Integer carryPeriods;

    @TableField("handler_id")
    private Long handlerId;

    @TableField("escalated_at")
    private LocalDateTime escalatedAt;

    @TableField("close_reason")
    private String closeReason;

    @TableField("closed_by")
    private Long closedBy;

    @TableField("closed_at")
    private LocalDateTime closedAt;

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
    public String getDiffNo() { return diffNo; }
    public void setDiffNo(String diffNo) { this.diffNo = diffNo; }
    public String getPeriodKey() { return periodKey; }
    public void setPeriodKey(String periodKey) { this.periodKey = periodKey; }
    public String getCurrentPeriodKey() { return currentPeriodKey; }
    public void setCurrentPeriodKey(String currentPeriodKey) { this.currentPeriodKey = currentPeriodKey; }
    public String getDiffType() { return diffType; }
    public void setDiffType(String diffType) { this.diffType = diffType; }
    public String getDimensionJson() { return dimensionJson; }
    public void setDimensionJson(String dimensionJson) { this.dimensionJson = dimensionJson; }
    public String getSourceBusinessType() { return sourceBusinessType; }
    public void setSourceBusinessType(String sourceBusinessType) { this.sourceBusinessType = sourceBusinessType; }
    public Long getSourceBusinessId() { return sourceBusinessId; }
    public void setSourceBusinessId(Long sourceBusinessId) { this.sourceBusinessId = sourceBusinessId; }
    public BigDecimal getLeftAmount() { return leftAmount; }
    public void setLeftAmount(BigDecimal leftAmount) { this.leftAmount = leftAmount; }
    public BigDecimal getRightAmount() { return rightAmount; }
    public void setRightAmount(BigDecimal rightAmount) { this.rightAmount = rightAmount; }
    public BigDecimal getDiffAmount() { return diffAmount; }
    public void setDiffAmount(BigDecimal diffAmount) { this.diffAmount = diffAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Integer getCarryPeriods() { return carryPeriods; }
    public void setCarryPeriods(Integer carryPeriods) { this.carryPeriods = carryPeriods; }
    public Long getHandlerId() { return handlerId; }
    public void setHandlerId(Long handlerId) { this.handlerId = handlerId; }
    public LocalDateTime getEscalatedAt() { return escalatedAt; }
    public void setEscalatedAt(LocalDateTime escalatedAt) { this.escalatedAt = escalatedAt; }
    public String getCloseReason() { return closeReason; }
    public void setCloseReason(String closeReason) { this.closeReason = closeReason; }
    public Long getClosedBy() { return closedBy; }
    public void setClosedBy(Long closedBy) { this.closedBy = closedBy; }
    public LocalDateTime getClosedAt() { return closedAt; }
    public void setClosedAt(LocalDateTime closedAt) { this.closedAt = closedAt; }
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
