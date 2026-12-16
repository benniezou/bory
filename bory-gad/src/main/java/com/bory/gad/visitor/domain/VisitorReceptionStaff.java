package com.bory.gad.visitor.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 访客接待人员安排（表 gad_visitor_reception_staff，追加式明细，无 version/del_flag）。
 *
 * <p>编辑接待时整组替换（旧行物理删除后重建）；唯一键 (reception_id, employee_id, staff_role)。
 */
@TableName("gad_visitor_reception_staff")
public class VisitorReceptionStaff implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String ROLE_OWNER = "OWNER";

    public static final String ROLE_ASSISTANT = "ASSISTANT";

    public static final String ROLE_DRIVER = "DRIVER";

    public static final String ROLE_GUIDE = "GUIDE";

    public static final String ROLE_OTHER = "OTHER";

    public static final String DEFAULT_STAFF_ROLE = ROLE_ASSISTANT;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("reception_id")
    private Long receptionId;

    @TableField("employee_id")
    private Long employeeId;

    @TableField("staff_role")
    private String staffRole;

    @TableField("start_at")
    private LocalDateTime startAt;

    @TableField("end_at")
    private LocalDateTime endAt;

    @TableField("remark")
    private String remark;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getReceptionId() { return receptionId; }
    public void setReceptionId(Long receptionId) { this.receptionId = receptionId; }
    public Long getEmployeeId() { return employeeId; }
    public void setEmployeeId(Long employeeId) { this.employeeId = employeeId; }
    public String getStaffRole() { return staffRole; }
    public void setStaffRole(String staffRole) { this.staffRole = staffRole; }
    public LocalDateTime getStartAt() { return startAt; }
    public void setStartAt(LocalDateTime startAt) { this.startAt = startAt; }
    public LocalDateTime getEndAt() { return endAt; }
    public void setEndAt(LocalDateTime endAt) { this.endAt = endAt; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
