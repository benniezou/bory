package com.bory.pm.domain;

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
import java.time.LocalDateTime;

/**
 * 项目预算主表
 *
 * @author bory
 * @date 2026-12-08
 */
@TableName("pm_project_budget")
public class PmProjectBudget extends BaseEntity {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;
    /** 项目ID */
    @TableField("project_id")
    private Long projectId;
    /** 预算编号 */
    @TableField("budget_no")
    private String budgetNo;
    /** 当前预算版本 */
    @TableField("budget_version")
    private Integer budgetVersion;
    /** 预算币种 */
    @TableField("currency")
    private String currency;
    /** 预算总额 */
    @TableField("total_budget_amount")
    private BigDecimal totalBudgetAmount;
    /** 已批准金额 */
    @TableField("approved_amount")
    private BigDecimal approvedAmount;
    /** 预算状态 */
    @TableField("status")
    private String status;
    /** 提交人 */
    @TableField("submitted_by")
    private Long submittedBy;
    /** 提交时间 */
    @TableField("submitted_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime submittedAt;
    /** 批准人 */
    @TableField("approved_by")
    private Long approvedBy;
    /** 批准时间 */
    @TableField("approved_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime approvedAt;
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
    public String getBudgetNo() { return budgetNo; }
    public void setBudgetNo(String budgetNo) { this.budgetNo = budgetNo; }
    public Integer getBudgetVersion() { return budgetVersion; }
    public void setBudgetVersion(Integer budgetVersion) { this.budgetVersion = budgetVersion; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public BigDecimal getTotalBudgetAmount() { return totalBudgetAmount; }
    public void setTotalBudgetAmount(BigDecimal totalBudgetAmount) { this.totalBudgetAmount = totalBudgetAmount; }
    public BigDecimal getApprovedAmount() { return approvedAmount; }
    public void setApprovedAmount(BigDecimal approvedAmount) { this.approvedAmount = approvedAmount; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Long getSubmittedBy() { return submittedBy; }
    public void setSubmittedBy(Long submittedBy) { this.submittedBy = submittedBy; }
    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime submittedAt) { this.submittedAt = submittedAt; }
    public Long getApprovedBy() { return approvedBy; }
    public void setApprovedBy(Long approvedBy) { this.approvedBy = approvedBy; }
    public LocalDateTime getApprovedAt() { return approvedAt; }
    public void setApprovedAt(LocalDateTime approvedAt) { this.approvedAt = approvedAt; }
    public String getUpdateByName() { return updateByName; }
    public void setUpdateByName(String updateByName) { this.updateByName = updateByName; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public Integer getIsDeleted() { return isDeleted; }
    public void setIsDeleted(Integer isDeleted) { this.isDeleted = isDeleted; }
}
