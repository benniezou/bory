package com.bory.pm.domain;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.PastOrPresent;

import com.fasterxml.jackson.annotation.JsonFormat;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.bory.common.core.domain.BaseEntity;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 项目实际成本记录表
 *
 * @author bory
 * @date 2026-12-08
 */
@TableName("pm_project_cost_record")
public class PmProjectCostRecord extends BaseEntity {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;
    /** 项目ID */
    @TableField("project_id")
    private Long projectId;
    /** 成本编号 */
    @TableField("cost_no")
    private String costNo;
    /** 成本发生日期 */
    @TableField("cost_date")
    @PastOrPresent(message = "成本发生日期不能是未来日期")
    private LocalDate costDate;
    /** 成本类别 */
    @TableField("cost_category")
    private String costCategory;
    /** 来源类型；本期MANUAL */
    @TableField("cost_source_type")
    private String costSourceType;
    /** 外部费用凭证号文本 */
    @TableField("source_doc_no")
    private String sourceDocNo;
    /** 成本说明 */
    @TableField("description")
    private String description;
    /** 数量/工时 */
    @TableField("quantity")
    private BigDecimal quantity;
    /** 计量单位/工时单位 */
    @TableField("unit_code")
    private String unitCode;
    /** 单价 */
    @TableField("unit_price")
    private BigDecimal unitPrice;
    /** 原币金额 */
    @TableField("amount")
    @DecimalMin(value = "0", message = "成本金额不能为空且不能为负数")
    private BigDecimal amount;
    /** 原币币种 */
    @TableField("currency")
    private String currency;
    /** 折算项目本位币汇率 */
    @TableField("fx_rate")
    private BigDecimal fxRate;
    /** 采用的汇率日期 */
    @TableField("fx_rate_date")
    private LocalDate fxRateDate;
    /** 汇率来源 */
    @TableField("fx_source")
    private String fxSource;
    /** 汇率档案ID */
    @TableField("fx_archive_id")
    private Long fxArchiveId;
    /** 汇率类型 */
    @TableField("fx_rate_type")
    private String fxRateType;
    /** 本位币金额 */
    @TableField("base_amount")
    private BigDecimal baseAmount;
    /** 成本审核状态 */
    @TableField("approval_status")
    private String approvalStatus;
    /** 提交人 */
    @TableField("submitted_by")
    private Long submittedBy;
    /** 审核人 */
    @TableField("approved_by")
    private Long approvedBy;
    /** 审核时间 */
    @TableField("approved_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime approvedAt;
    /** 费用凭证文件ID */
    @TableField("evidence_file_id")
    private Long evidenceFileId;
    /** 更新者姓名 */
    @TableField(value = "update_by_name", fill = FieldFill.INSERT_UPDATE)
    private String updateByName;
    /** 乐观锁版本号(本仓已注册 OptimisticLockerInnerInterceptor，@Version 生效；0 行更新由 OptimisticLockUtils.checkUpdated 转冲突) */
    @Version
    @TableField("version")
    private Integer version;
    /** 删除标志(0存在 2删除) */
    @TableLogic(value = "0", delval = "2")
    @TableField("is_deleted")
    private Integer isDeleted;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }
    public String getCostNo() { return costNo; }
    public void setCostNo(String costNo) { this.costNo = costNo; }
    public LocalDate getCostDate() { return costDate; }
    public void setCostDate(LocalDate costDate) { this.costDate = costDate; }
    public String getCostCategory() { return costCategory; }
    public void setCostCategory(String costCategory) { this.costCategory = costCategory; }
    public String getCostSourceType() { return costSourceType; }
    public void setCostSourceType(String costSourceType) { this.costSourceType = costSourceType; }
    public String getSourceDocNo() { return sourceDocNo; }
    public void setSourceDocNo(String sourceDocNo) { this.sourceDocNo = sourceDocNo; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public BigDecimal getQuantity() { return quantity; }
    public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }
    public String getUnitCode() { return unitCode; }
    public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public BigDecimal getFxRate() { return fxRate; }
    public void setFxRate(BigDecimal fxRate) { this.fxRate = fxRate; }
    public LocalDate getFxRateDate() { return fxRateDate; }
    public void setFxRateDate(LocalDate fxRateDate) { this.fxRateDate = fxRateDate; }
    public String getFxSource() { return fxSource; }
    public void setFxSource(String fxSource) { this.fxSource = fxSource; }
    public Long getFxArchiveId() { return fxArchiveId; }
    public void setFxArchiveId(Long fxArchiveId) { this.fxArchiveId = fxArchiveId; }
    public String getFxRateType() { return fxRateType; }
    public void setFxRateType(String fxRateType) { this.fxRateType = fxRateType; }
    public BigDecimal getBaseAmount() { return baseAmount; }
    public void setBaseAmount(BigDecimal baseAmount) { this.baseAmount = baseAmount; }
    public String getApprovalStatus() { return approvalStatus; }
    public void setApprovalStatus(String approvalStatus) { this.approvalStatus = approvalStatus; }
    public Long getSubmittedBy() { return submittedBy; }
    public void setSubmittedBy(Long submittedBy) { this.submittedBy = submittedBy; }
    public Long getApprovedBy() { return approvedBy; }
    public void setApprovedBy(Long approvedBy) { this.approvedBy = approvedBy; }
    public LocalDateTime getApprovedAt() { return approvedAt; }
    public void setApprovedAt(LocalDateTime approvedAt) { this.approvedAt = approvedAt; }
    public Long getEvidenceFileId() { return evidenceFileId; }
    public void setEvidenceFileId(Long evidenceFileId) { this.evidenceFileId = evidenceFileId; }
    public String getUpdateByName() { return updateByName; }
    public void setUpdateByName(String updateByName) { this.updateByName = updateByName; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public Integer getIsDeleted() { return isDeleted; }
    public void setIsDeleted(Integer isDeleted) { this.isDeleted = isDeleted; }
}
