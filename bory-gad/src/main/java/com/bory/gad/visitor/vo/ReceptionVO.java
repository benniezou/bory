package com.bory.gad.visitor.vo;

import java.util.List;

/** 接待安排出参（05.8）。ID 一律字符串出，时间 yyyy-MM-dd HH:mm:ss。 */
public class ReceptionVO {

    private String id;

    private String companyId;

    private String receptionNo;

    private String appointmentId;

    private String receptionType;

    private String receptionDeptId;

    private String receptionEmployeeId;

    private String backupEmployeeId;

    private String plannedStartAt;

    private String plannedEndAt;

    private String receptionLocationId;

    private String receptionPlan;

    private String status;

    private String actualStartAt;

    private String actualEndAt;

    private String receptionResult;

    private String remark;

    private String createdBy;

    private String createdAt;

    private String updatedBy;

    private String updatedAt;

    private Integer version;

    private List<ReceptionStaffVO> staff;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getReceptionNo() { return receptionNo; }
    public void setReceptionNo(String receptionNo) { this.receptionNo = receptionNo; }
    public String getAppointmentId() { return appointmentId; }
    public void setAppointmentId(String appointmentId) { this.appointmentId = appointmentId; }
    public String getReceptionType() { return receptionType; }
    public void setReceptionType(String receptionType) { this.receptionType = receptionType; }
    public String getReceptionDeptId() { return receptionDeptId; }
    public void setReceptionDeptId(String receptionDeptId) { this.receptionDeptId = receptionDeptId; }
    public String getReceptionEmployeeId() { return receptionEmployeeId; }
    public void setReceptionEmployeeId(String receptionEmployeeId) { this.receptionEmployeeId = receptionEmployeeId; }
    public String getBackupEmployeeId() { return backupEmployeeId; }
    public void setBackupEmployeeId(String backupEmployeeId) { this.backupEmployeeId = backupEmployeeId; }
    public String getPlannedStartAt() { return plannedStartAt; }
    public void setPlannedStartAt(String plannedStartAt) { this.plannedStartAt = plannedStartAt; }
    public String getPlannedEndAt() { return plannedEndAt; }
    public void setPlannedEndAt(String plannedEndAt) { this.plannedEndAt = plannedEndAt; }
    public String getReceptionLocationId() { return receptionLocationId; }
    public void setReceptionLocationId(String receptionLocationId) { this.receptionLocationId = receptionLocationId; }
    public String getReceptionPlan() { return receptionPlan; }
    public void setReceptionPlan(String receptionPlan) { this.receptionPlan = receptionPlan; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getActualStartAt() { return actualStartAt; }
    public void setActualStartAt(String actualStartAt) { this.actualStartAt = actualStartAt; }
    public String getActualEndAt() { return actualEndAt; }
    public void setActualEndAt(String actualEndAt) { this.actualEndAt = actualEndAt; }
    public String getReceptionResult() { return receptionResult; }
    public void setReceptionResult(String receptionResult) { this.receptionResult = receptionResult; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public List<ReceptionStaffVO> getStaff() { return staff; }
    public void setStaff(List<ReceptionStaffVO> staff) { this.staff = staff; }
}
