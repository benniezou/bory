package com.bory.gad.visitor.dto;

/** 接待人员安排入参（接待新增/修改时随主单提交）。 */
public class ReceptionStaffInput {

    private Long employeeId;

    /** OWNER/ASSISTANT/DRIVER/GUIDE/OTHER，空则 ASSISTANT */
    private String staffRole;

    private String startAt;

    private String endAt;

    private String remark;

    public Long getEmployeeId() { return employeeId; }
    public void setEmployeeId(Long employeeId) { this.employeeId = employeeId; }
    public String getStaffRole() { return staffRole; }
    public void setStaffRole(String staffRole) { this.staffRole = staffRole; }
    public String getStartAt() { return startAt; }
    public void setStartAt(String startAt) { this.startAt = startAt; }
    public String getEndAt() { return endAt; }
    public void setEndAt(String endAt) { this.endAt = endAt; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
