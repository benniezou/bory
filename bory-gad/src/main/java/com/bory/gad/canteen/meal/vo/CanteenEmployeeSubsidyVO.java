package com.bory.gad.canteen.meal.vo;

/** 员工餐饮补贴资格视图。 */
public class CanteenEmployeeSubsidyVO {

    private String id;
    private String companyId;
    private String employeeId;
    private String employeeName;
    private String subsidyRuleId;
    private String validFrom;
    private String validTo;
    private String subsidyStatus;
    private String sourceType;
    private String confirmedBy;
    private String confirmedAt;
    private String createdAt;
    private String updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getEmployeeId() { return employeeId; }
    public void setEmployeeId(String employeeId) { this.employeeId = employeeId; }
    public String getEmployeeName() { return employeeName; }
    public void setEmployeeName(String employeeName) { this.employeeName = employeeName; }
    public String getSubsidyRuleId() { return subsidyRuleId; }
    public void setSubsidyRuleId(String subsidyRuleId) { this.subsidyRuleId = subsidyRuleId; }
    public String getValidFrom() { return validFrom; }
    public void setValidFrom(String validFrom) { this.validFrom = validFrom; }
    public String getValidTo() { return validTo; }
    public void setValidTo(String validTo) { this.validTo = validTo; }
    public String getSubsidyStatus() { return subsidyStatus; }
    public void setSubsidyStatus(String subsidyStatus) { this.subsidyStatus = subsidyStatus; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public String getConfirmedBy() { return confirmedBy; }
    public void setConfirmedBy(String confirmedBy) { this.confirmedBy = confirmedBy; }
    public String getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(String confirmedAt) { this.confirmedAt = confirmedAt; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
