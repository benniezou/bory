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
 * 直接采购授权限额（表 gad_direct_purchase_limit，GAD-02.1.5 D03）。
 *
 * <p>授权配置而非审批引擎：约束「谁可以直接买、能买多少」。
 * 三重校验 = 角色（role_key）+ 物品分类（category_id，NULL=全部分类）+ 单次金额（max_single_amount），
 * 任一超限即拒绝；月度累计与供应商+分类滚动窗口上限用于拆单规避检测。
 */
@TableName("gad_direct_purchase_limit")
public class DirectPurchaseLimit implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String STATUS_ACTIVE = "ACTIVE";

    public static final String STATUS_DISABLED = "DISABLED";

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("limit_name")
    private String limitName;

    @TableField("role_key")
    private String roleKey;

    @TableField("category_id")
    private Long categoryId;

    @TableField("max_single_amount")
    private BigDecimal maxSingleAmount;

    @TableField("max_monthly_amount")
    private BigDecimal maxMonthlyAmount;

    @TableField("max_supplier_daily_amount")
    private BigDecimal maxSupplierDailyAmount;

    @TableField("currency_code")
    private String currencyCode;

    @TableField("effective_from")
    private LocalDate effectiveFrom;

    @TableField("effective_to")
    private LocalDate effectiveTo;

    @TableField("status")
    private String status;

    @TableField("reason")
    private String reason;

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
    public String getLimitName() { return limitName; }
    public void setLimitName(String limitName) { this.limitName = limitName; }
    public String getRoleKey() { return roleKey; }
    public void setRoleKey(String roleKey) { this.roleKey = roleKey; }
    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }
    public BigDecimal getMaxSingleAmount() { return maxSingleAmount; }
    public void setMaxSingleAmount(BigDecimal maxSingleAmount) { this.maxSingleAmount = maxSingleAmount; }
    public BigDecimal getMaxMonthlyAmount() { return maxMonthlyAmount; }
    public void setMaxMonthlyAmount(BigDecimal maxMonthlyAmount) { this.maxMonthlyAmount = maxMonthlyAmount; }
    public BigDecimal getMaxSupplierDailyAmount() { return maxSupplierDailyAmount; }
    public void setMaxSupplierDailyAmount(BigDecimal maxSupplierDailyAmount) { this.maxSupplierDailyAmount = maxSupplierDailyAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public LocalDate getEffectiveFrom() { return effectiveFrom; }
    public void setEffectiveFrom(LocalDate effectiveFrom) { this.effectiveFrom = effectiveFrom; }
    public LocalDate getEffectiveTo() { return effectiveTo; }
    public void setEffectiveTo(LocalDate effectiveTo) { this.effectiveTo = effectiveTo; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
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
