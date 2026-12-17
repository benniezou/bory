package com.bory.gad.canteen.meal.dto;

import java.time.LocalDate;

/** 员工餐饮补贴资格新增/修改请求（新建固定 ACTIVE，确认/停用/失效/作废走独立动作）。 */
public class CanteenEmployeeSubsidyUpsertRequest {

    private Long id;

    private Long companyId;

    private Long employeeId;

    private String employeeName;

    private Long subsidyRuleId;

    private LocalDate validFrom;

    private LocalDate validTo;

    private String subsidyStatus;

    private String sourceType;

    private Long confirmedBy;

    private String changeReason;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getEmployeeId() { return employeeId; }
    public void setEmployeeId(Long employeeId) { this.employeeId = employeeId; }
    public String getEmployeeName() { return employeeName; }
    public void setEmployeeName(String employeeName) { this.employeeName = employeeName; }
    public Long getSubsidyRuleId() { return subsidyRuleId; }
    public void setSubsidyRuleId(Long subsidyRuleId) { this.subsidyRuleId = subsidyRuleId; }
    public LocalDate getValidFrom() { return validFrom; }
    public void setValidFrom(LocalDate validFrom) { this.validFrom = validFrom; }
    public LocalDate getValidTo() { return validTo; }
    public void setValidTo(LocalDate validTo) { this.validTo = validTo; }
    public String getSubsidyStatus() { return subsidyStatus; }
    public void setSubsidyStatus(String subsidyStatus) { this.subsidyStatus = subsidyStatus; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public Long getConfirmedBy() { return confirmedBy; }
    public void setConfirmedBy(Long confirmedBy) { this.confirmedBy = confirmedBy; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
}
