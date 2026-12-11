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
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 项目主表
 *
 * @author bory
 * @date 2026-12-08
 */
@TableName("pm_project")
public class PmProject extends BaseEntity {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;
    /** 所属公司ID */
    @TableField("company_id")
    private Long companyId;
    /** 项目编号 */
    @TableField("project_no")
    private String projectNo;
    /** 项目名称 */
    @TableField("project_name")
    private String projectName;
    /** 项目分类编码（不拆三种项目流程） */
    @TableField("project_type_code")
    private String projectTypeCode;
    /** 项目来源 */
    @TableField("project_source")
    private String projectSource;
    /** 客户ID，项目必须关联客户 */
    @TableField("customer_id")
    private Long customerId;
    /** 客户编码快照 */
    @TableField("customer_code")
    private String customerCode;
    /** 客户名称快照 */
    @TableField("customer_name")
    private String customerName;
    /** 客户联系人ID */
    @TableField("customer_contact_id")
    private Long customerContactId;
    /** 项目产品/成品物料ID */
    @TableField("product_id")
    private Long productId;
    /** 产品编码快照 */
    @TableField("product_code")
    private String productCode;
    /** 产品名称快照 */
    @TableField("product_name")
    private String productName;
    /** 项目负责人用户ID，允许跨部门 */
    @TableField("owner_user_id")
    private Long ownerUserId;
    /** 负责人所属部门快照，不作为限制 */
    @TableField("owner_dept_id")
    private Long ownerDeptId;
    /** 优先级 */
    @TableField("priority")
    private String priority;
    /** 项目状态 */
    @TableField("status")
    private String status;
    /** 项目核算本位币 */
    @TableField("base_currency")
    private String baseCurrency;
    /** 计划开始日期 */
    @TableField("plan_start_date")
    private LocalDate planStartDate;
    /** 计划结束日期 */
    @TableField("plan_end_date")
    private LocalDate planEndDate;
    /** 实际开始日期 */
    @TableField("actual_start_date")
    private LocalDate actualStartDate;
    /** 实际结束日期 */
    @TableField("actual_end_date")
    private LocalDate actualEndDate;
    /** 项目进度0-100 */
    @TableField("progress_percent")
    private BigDecimal progressPercent;
    /** 结项状态：NOT_STARTED/CHECKING/READY/CLOSED/REJECTED */
    @TableField("closure_status")
    private String closureStatus;
    /** 实际结项时间 */
    @TableField("closed_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime closedAt;
    /** 结项操作人 */
    @TableField("closed_by")
    private Long closedBy;
    /** 当前有效结项记录ID */
    @TableField("closure_record_id")
    private Long closureRecordId;
    /** 项目描述 */
    @TableField("description")
    private String description;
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
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getProjectNo() { return projectNo; }
    public void setProjectNo(String projectNo) { this.projectNo = projectNo; }
    public String getProjectName() { return projectName; }
    public void setProjectName(String projectName) { this.projectName = projectName; }
    public String getProjectTypeCode() { return projectTypeCode; }
    public void setProjectTypeCode(String projectTypeCode) { this.projectTypeCode = projectTypeCode; }
    public String getProjectSource() { return projectSource; }
    public void setProjectSource(String projectSource) { this.projectSource = projectSource; }
    public Long getCustomerId() { return customerId; }
    public void setCustomerId(Long customerId) { this.customerId = customerId; }
    public String getCustomerCode() { return customerCode; }
    public void setCustomerCode(String customerCode) { this.customerCode = customerCode; }
    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }
    public Long getCustomerContactId() { return customerContactId; }
    public void setCustomerContactId(Long customerContactId) { this.customerContactId = customerContactId; }
    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }
    public String getProductCode() { return productCode; }
    public void setProductCode(String productCode) { this.productCode = productCode; }
    public String getProductName() { return productName; }
    public void setProductName(String productName) { this.productName = productName; }
    public Long getOwnerUserId() { return ownerUserId; }
    public void setOwnerUserId(Long ownerUserId) { this.ownerUserId = ownerUserId; }
    public Long getOwnerDeptId() { return ownerDeptId; }
    public void setOwnerDeptId(Long ownerDeptId) { this.ownerDeptId = ownerDeptId; }
    public String getPriority() { return priority; }
    public void setPriority(String priority) { this.priority = priority; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getBaseCurrency() { return baseCurrency; }
    public void setBaseCurrency(String baseCurrency) { this.baseCurrency = baseCurrency; }
    public LocalDate getPlanStartDate() { return planStartDate; }
    public void setPlanStartDate(LocalDate planStartDate) { this.planStartDate = planStartDate; }
    public LocalDate getPlanEndDate() { return planEndDate; }
    public void setPlanEndDate(LocalDate planEndDate) { this.planEndDate = planEndDate; }
    public LocalDate getActualStartDate() { return actualStartDate; }
    public void setActualStartDate(LocalDate actualStartDate) { this.actualStartDate = actualStartDate; }
    public LocalDate getActualEndDate() { return actualEndDate; }
    public void setActualEndDate(LocalDate actualEndDate) { this.actualEndDate = actualEndDate; }
    public BigDecimal getProgressPercent() { return progressPercent; }
    public void setProgressPercent(BigDecimal progressPercent) { this.progressPercent = progressPercent; }
    public String getClosureStatus() { return closureStatus; }
    public void setClosureStatus(String closureStatus) { this.closureStatus = closureStatus; }
    public LocalDateTime getClosedAt() { return closedAt; }
    public void setClosedAt(LocalDateTime closedAt) { this.closedAt = closedAt; }
    public Long getClosedBy() { return closedBy; }
    public void setClosedBy(Long closedBy) { this.closedBy = closedBy; }
    public Long getClosureRecordId() { return closureRecordId; }
    public void setClosureRecordId(Long closureRecordId) { this.closureRecordId = closureRecordId; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getUpdateByName() { return updateByName; }
    public void setUpdateByName(String updateByName) { this.updateByName = updateByName; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public Integer getIsDeleted() { return isDeleted; }
    public void setIsDeleted(Integer isDeleted) { this.isDeleted = isDeleted; }
}
