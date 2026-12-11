package com.bory.pm.domain.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 研发扩展档新增/编辑请求
 *
 * @author bory
 * @date 2026-12-08
 */
public class PmRdProfileSaveDTO
{
    /** 编辑时必填 */
    private Long id;
    /** 编辑时必填（乐观锁） */
    private Integer version;
    /** 新增时必填 */
    private Long projectId;
    private String customerRequestNo;
    private String customerProductModel;
    private String targetProductModel;
    private BigDecimal targetSampleQty;
    private LocalDate targetSampleDate;
    private LocalDate targetMassDate;
    private BigDecimal targetUnitPrice;
    private String targetCurrency;
    private String productSpecSummary;
    private String technicalRequirement;
    private String testRequirement;
    private String certificationRequirement;
    private Long rdLeaderUserId;
    /** 客户确认状态，空则 PENDING */
    private String customerApprovalStatus;
    private String remark;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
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
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
