package com.bory.gad.visitor.dto;

import java.util.List;

/** 接待安排新增/修改请求（新增时不含 id/version；修改时带 id 与 version）。 */
public class ReceptionRequest {

    private Long id;

    private Long companyId;

    private Long appointmentId;

    /** NORMAL/VIP/GROUP/MEETING/OTHER，空则 NORMAL */
    private String receptionType;

    private Long receptionDeptId;

    private Long receptionEmployeeId;

    private Long backupEmployeeId;

    /** 计划接待开始时间（必填） */
    private String plannedStartAt;

    /** 计划接待结束时间（可空；若在则须晚于开始时间） */
    private String plannedEndAt;

    private Long receptionLocationId;

    private String receptionPlan;

    private String remark;

    private List<ReceptionStaffInput> staff;

    /** 乐观锁版本（修改必填，取详情返回值） */
    private Integer version;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getAppointmentId() { return appointmentId; }
    public void setAppointmentId(Long appointmentId) { this.appointmentId = appointmentId; }
    public String getReceptionType() { return receptionType; }
    public void setReceptionType(String receptionType) { this.receptionType = receptionType; }
    public Long getReceptionDeptId() { return receptionDeptId; }
    public void setReceptionDeptId(Long receptionDeptId) { this.receptionDeptId = receptionDeptId; }
    public Long getReceptionEmployeeId() { return receptionEmployeeId; }
    public void setReceptionEmployeeId(Long receptionEmployeeId) { this.receptionEmployeeId = receptionEmployeeId; }
    public Long getBackupEmployeeId() { return backupEmployeeId; }
    public void setBackupEmployeeId(Long backupEmployeeId) { this.backupEmployeeId = backupEmployeeId; }
    public String getPlannedStartAt() { return plannedStartAt; }
    public void setPlannedStartAt(String plannedStartAt) { this.plannedStartAt = plannedStartAt; }
    public String getPlannedEndAt() { return plannedEndAt; }
    public void setPlannedEndAt(String plannedEndAt) { this.plannedEndAt = plannedEndAt; }
    public Long getReceptionLocationId() { return receptionLocationId; }
    public void setReceptionLocationId(Long receptionLocationId) { this.receptionLocationId = receptionLocationId; }
    public String getReceptionPlan() { return receptionPlan; }
    public void setReceptionPlan(String receptionPlan) { this.receptionPlan = receptionPlan; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public List<ReceptionStaffInput> getStaff() { return staff; }
    public void setStaff(List<ReceptionStaffInput> staff) { this.staff = staff; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
}
