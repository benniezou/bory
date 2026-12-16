package com.bory.gad.visitor.vo;

/** 接待人员安排出参。 */
public class ReceptionStaffVO {

    private String id;

    private String receptionId;

    private String employeeId;

    private String staffRole;

    private String startAt;

    private String endAt;

    private String remark;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getReceptionId() { return receptionId; }
    public void setReceptionId(String receptionId) { this.receptionId = receptionId; }
    public String getEmployeeId() { return employeeId; }
    public void setEmployeeId(String employeeId) { this.employeeId = employeeId; }
    public String getStaffRole() { return staffRole; }
    public void setStaffRole(String staffRole) { this.staffRole = staffRole; }
    public String getStartAt() { return startAt; }
    public void setStartAt(String startAt) { this.startAt = startAt; }
    public String getEndAt() { return endAt; }
    public void setEndAt(String endAt) { this.endAt = endAt; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
