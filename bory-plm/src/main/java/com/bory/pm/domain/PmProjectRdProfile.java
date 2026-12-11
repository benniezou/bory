package com.bory.pm.domain;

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

/**
 * 研发项目扩展表
 *
 * @author bory
 * @date 2026-12-08
 */
@TableName("pm_project_rd_profile")
public class PmProjectRdProfile extends BaseEntity {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;
    /** 项目ID */
    @TableField("project_id")
    private Long projectId;
    /** 客户需求编号 */
    @TableField("customer_request_no")
    private String customerRequestNo;
    /** 客户产品型号 */
    @TableField("customer_product_model")
    private String customerProductModel;
    /** 内部目标型号 */
    @TableField("target_product_model")
    private String targetProductModel;
    /** 目标样品数量 */
    @TableField("target_sample_qty")
    private BigDecimal targetSampleQty;
    /** 目标样品日期 */
    @TableField("target_sample_date")
    private LocalDate targetSampleDate;
    /** 目标量产日期 */
    @TableField("target_mass_date")
    private LocalDate targetMassDate;
    /** 目标单价（非实际成本） */
    @TableField("target_unit_price")
    private BigDecimal targetUnitPrice;
    /** 目标币种 */
    @TableField("target_currency")
    private String targetCurrency;
    /** 产品规格摘要 */
    @TableField("product_spec_summary")
    private String productSpecSummary;
    /** 技术要求 */
    @TableField("technical_requirement")
    private String technicalRequirement;
    /** 测试要求 */
    @TableField("test_requirement")
    private String testRequirement;
    /** 认证要求 */
    @TableField("certification_requirement")
    private String certificationRequirement;
    /** 研发负责人，可跨部门 */
    @TableField("rd_leader_user_id")
    private Long rdLeaderUserId;
    /** 客户确认状态 */
    @TableField("customer_approval_status")
    private String customerApprovalStatus;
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
    public String getCustomerRequestNo() { return customerRequestNo; }
    public void setCustomerRequestNo(String customerRequestNo) { this.customerRequestNo = customerRequestNo; }
    public String getCustomerProductModel() { return customerProductModel; }
    public void setCustomerProductModel(String customerProductModel) { this.customerProductModel = customerProductModel; }
    public String getTargetProductModel() { return targetProductModel; }
    public void setTargetProductModel(String targetProductModel) { this.targetProductModel = targetProductModel; }
    public BigDecimal getTargetSampleQty() { return targetSampleQty; }
    public void setTargetSampleQty(BigDecimal targetSampleQty) { this.targetSampleQty = targetSampleQty; }
    public LocalDate getTargetSampleDate() { return targetSampleDate; }
    public void setTargetSampleDate(LocalDate targetSampleDate) { this.targetSampleDate = targetSampleDate; }
    public LocalDate getTargetMassDate() { return targetMassDate; }
    public void setTargetMassDate(LocalDate targetMassDate) { this.targetMassDate = targetMassDate; }
    public BigDecimal getTargetUnitPrice() { return targetUnitPrice; }
    public void setTargetUnitPrice(BigDecimal targetUnitPrice) { this.targetUnitPrice = targetUnitPrice; }
    public String getTargetCurrency() { return targetCurrency; }
    public void setTargetCurrency(String targetCurrency) { this.targetCurrency = targetCurrency; }
    public String getProductSpecSummary() { return productSpecSummary; }
    public void setProductSpecSummary(String productSpecSummary) { this.productSpecSummary = productSpecSummary; }
    public String getTechnicalRequirement() { return technicalRequirement; }
    public void setTechnicalRequirement(String technicalRequirement) { this.technicalRequirement = technicalRequirement; }
    public String getTestRequirement() { return testRequirement; }
    public void setTestRequirement(String testRequirement) { this.testRequirement = testRequirement; }
    public String getCertificationRequirement() { return certificationRequirement; }
    public void setCertificationRequirement(String certificationRequirement) { this.certificationRequirement = certificationRequirement; }
    public Long getRdLeaderUserId() { return rdLeaderUserId; }
    public void setRdLeaderUserId(Long rdLeaderUserId) { this.rdLeaderUserId = rdLeaderUserId; }
    public String getCustomerApprovalStatus() { return customerApprovalStatus; }
    public void setCustomerApprovalStatus(String customerApprovalStatus) { this.customerApprovalStatus = customerApprovalStatus; }
    public String getUpdateByName() { return updateByName; }
    public void setUpdateByName(String updateByName) { this.updateByName = updateByName; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public Integer getIsDeleted() { return isDeleted; }
    public void setIsDeleted(Integer isDeleted) { this.isDeleted = isDeleted; }
}
