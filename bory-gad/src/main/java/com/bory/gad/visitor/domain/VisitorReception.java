package com.bory.gad.visitor.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 访客接待安排（表 gad_visitor_reception，GAD-05 05.8）。
 *
 * <p>团体来访为一份接待；状态机：PLANNED/READY → IN_PROGRESS → COMPLETED，
 * PLANNED/READY 可 CANCELLED。接待单号由编码引擎发号（GAD_VISITOR_RECEPTION → GAD-VR-XXXXXX）。
 */
@TableName("gad_visitor_reception")
public class VisitorReception implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String STATUS_PLANNED = "PLANNED";

    public static final String STATUS_READY = "READY";

    public static final String STATUS_IN_PROGRESS = "IN_PROGRESS";

    public static final String STATUS_COMPLETED = "COMPLETED";

    public static final String STATUS_CANCELLED = "CANCELLED";

    public static final String DEFAULT_RECEPTION_TYPE = "NORMAL";

    public static final String NUMBER_BUSINESS_TYPE = "GAD_VISITOR_RECEPTION";

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("reception_no")
    private String receptionNo;

    @TableField("appointment_id")
    private Long appointmentId;

    @TableField("reception_type")
    private String receptionType;

    @TableField("reception_dept_id")
    private Long receptionDeptId;

    @TableField("reception_employee_id")
    private Long receptionEmployeeId;

    @TableField("backup_employee_id")
    private Long backupEmployeeId;

    @TableField("planned_start_at")
    private LocalDateTime plannedStartAt;

    @TableField("planned_end_at")
    private LocalDateTime plannedEndAt;

    @TableField("reception_location_id")
    private Long receptionLocationId;

    @TableField("reception_plan")
    private String receptionPlan;

    @TableField("status")
    private String status;

    @TableField("actual_start_at")
    private LocalDateTime actualStartAt;

    @TableField("actual_end_at")
    private LocalDateTime actualEndAt;

    @TableField("reception_result")
    private String receptionResult;

    @TableField("remark")
    private String remark;

    @TableField("created_by")
    private Long createdBy;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_by")
    private Long updatedBy;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    @Version
    @TableField("version_no")
    private Integer versionNo;

    @TableLogic(value = "0", delval = "2")
    @TableField("del_flag")
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getReceptionNo() { return receptionNo; }
    public void setReceptionNo(String receptionNo) { this.receptionNo = receptionNo; }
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
    public LocalDateTime getPlannedStartAt() { return plannedStartAt; }
    public void setPlannedStartAt(LocalDateTime plannedStartAt) { this.plannedStartAt = plannedStartAt; }
    public LocalDateTime getPlannedEndAt() { return plannedEndAt; }
    public void setPlannedEndAt(LocalDateTime plannedEndAt) { this.plannedEndAt = plannedEndAt; }
    public Long getReceptionLocationId() { return receptionLocationId; }
    public void setReceptionLocationId(Long receptionLocationId) { this.receptionLocationId = receptionLocationId; }
    public String getReceptionPlan() { return receptionPlan; }
    public void setReceptionPlan(String receptionPlan) { this.receptionPlan = receptionPlan; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getActualStartAt() { return actualStartAt; }
    public void setActualStartAt(LocalDateTime actualStartAt) { this.actualStartAt = actualStartAt; }
    public LocalDateTime getActualEndAt() { return actualEndAt; }
    public void setActualEndAt(LocalDateTime actualEndAt) { this.actualEndAt = actualEndAt; }
    public String getReceptionResult() { return receptionResult; }
    public void setReceptionResult(String receptionResult) { this.receptionResult = receptionResult; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public Long getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(Long updatedBy) { this.updatedBy = updatedBy; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public Integer getVersionNo() { return versionNo; }
    public void setVersionNo(Integer versionNo) { this.versionNo = versionNo; }
    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
