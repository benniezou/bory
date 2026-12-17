package com.bory.gad.vehicle.archive.dto;

import java.time.LocalDate;

/** 驾驶员档案新增/修改请求。 */
public class VehicleDriverUpsertRequest {

    private Long id;

    private Long companyId;

    private Long siteId;

    private Long employeeId;

    private String employeeName;

    private String employeeNo;

    private Long departmentId;

    /** DRIVER/FORKLIFT_OPERATOR/BOTH */
    private String driverType;

    private String mobile;

    /** PENDING/QUALIFIED/EXPIRED/UNQUALIFIED */
    private String qualificationStatus;

    private LocalDate effectiveFrom;

    private LocalDate effectiveTo;

    private String remark;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getSiteId() { return siteId; }
    public void setSiteId(Long siteId) { this.siteId = siteId; }
    public Long getEmployeeId() { return employeeId; }
    public void setEmployeeId(Long employeeId) { this.employeeId = employeeId; }
    public String getEmployeeName() { return employeeName; }
    public void setEmployeeName(String employeeName) { this.employeeName = employeeName; }
    public String getEmployeeNo() { return employeeNo; }
    public void setEmployeeNo(String employeeNo) { this.employeeNo = employeeNo; }
    public Long getDepartmentId() { return departmentId; }
    public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }
    public String getDriverType() { return driverType; }
    public void setDriverType(String driverType) { this.driverType = driverType; }
    public String getMobile() { return mobile; }
    public void setMobile(String mobile) { this.mobile = mobile; }
    public String getQualificationStatus() { return qualificationStatus; }
    public void setQualificationStatus(String qualificationStatus) { this.qualificationStatus = qualificationStatus; }
    public LocalDate getEffectiveFrom() { return effectiveFrom; }
    public void setEffectiveFrom(LocalDate effectiveFrom) { this.effectiveFrom = effectiveFrom; }
    public LocalDate getEffectiveTo() { return effectiveTo; }
    public void setEffectiveTo(LocalDate effectiveTo) { this.effectiveTo = effectiveTo; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
