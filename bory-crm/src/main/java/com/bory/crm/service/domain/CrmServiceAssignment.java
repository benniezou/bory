package com.bory.crm.service.domain;

import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.common.domain.CrmAuditEntity;

/**
 * 服务分派记录（crm_service_assignment），只追加保留历史。
 */
@TableName("crm_service_assignment")
public class CrmServiceAssignment extends CrmAuditEntity
{
    private static final long serialVersionUID = 1L;

    @TableField("ticket_id")
    private Long ticketId;

    @TableField("assignment_no")
    private Integer assignmentNo;

    @TableField(value = "from_employee_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long fromEmployeeId;

    @TableField(value = "to_employee_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long toEmployeeId;

    @TableField(value = "from_dept_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long fromDeptId;

    @TableField(value = "to_dept_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long toDeptId;

    @TableField(value = "assignment_reason", updateStrategy = FieldStrategy.ALWAYS)
    private String assignmentReason;

    @TableField(value = "assigned_by", updateStrategy = FieldStrategy.ALWAYS)
    private Long assignedBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "assigned_at", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime assignedAt;

    public Long getTicketId() { return ticketId; }
    public void setTicketId(Long ticketId) { this.ticketId = ticketId; }
    public Integer getAssignmentNo() { return assignmentNo; }
    public void setAssignmentNo(Integer assignmentNo) { this.assignmentNo = assignmentNo; }
    public Long getFromEmployeeId() { return fromEmployeeId; }
    public void setFromEmployeeId(Long fromEmployeeId) { this.fromEmployeeId = fromEmployeeId; }
    public Long getToEmployeeId() { return toEmployeeId; }
    public void setToEmployeeId(Long toEmployeeId) { this.toEmployeeId = toEmployeeId; }
    public Long getFromDeptId() { return fromDeptId; }
    public void setFromDeptId(Long fromDeptId) { this.fromDeptId = fromDeptId; }
    public Long getToDeptId() { return toDeptId; }
    public void setToDeptId(Long toDeptId) { this.toDeptId = toDeptId; }
    public String getAssignmentReason() { return assignmentReason; }
    public void setAssignmentReason(String assignmentReason) { this.assignmentReason = assignmentReason; }
    public Long getAssignedBy() { return assignedBy; }
    public void setAssignedBy(Long assignedBy) { this.assignedBy = assignedBy; }
    public LocalDateTime getAssignedAt() { return assignedAt; }
    public void setAssignedAt(LocalDateTime assignedAt) { this.assignedAt = assignedAt; }
}
