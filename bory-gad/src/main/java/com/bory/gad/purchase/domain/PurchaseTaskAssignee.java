package com.bory.gad.purchase.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 采购任务参与人（表 gad_purchase_task_assignee，GAD-02.1.4 D02）。
 *
 * <p>一名主办（OWNER）+ 多名协办（COLLABORATOR）；改派时旧记录置 revoked_at 保留历史，
 * 新记录另行插入（uk_gad_task_assignee 按 task+user+role 唯一，重派同一人前先逻辑删除旧行）。
 */
@TableName("gad_purchase_task_assignee")
public class PurchaseTaskAssignee implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("task_id")
    private Long taskId;

    @TableField("user_id")
    private Long userId;

    @TableField("user_name_snapshot")
    private String userNameSnapshot;

    @TableField("nick_name_snapshot")
    private String nickNameSnapshot;

    @TableField("participant_role")
    private String participantRole;

    @TableField("assigned_by")
    private Long assignedBy;

    @TableField("assigned_at")
    private LocalDateTime assignedAt;

    @TableField("revoked_at")
    private LocalDateTime revokedAt;

    @TableLogic(value = "0", delval = "2")
    @TableField("del_flag")
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getTaskId() { return taskId; }
    public void setTaskId(Long taskId) { this.taskId = taskId; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getUserNameSnapshot() { return userNameSnapshot; }
    public void setUserNameSnapshot(String userNameSnapshot) { this.userNameSnapshot = userNameSnapshot; }
    public String getNickNameSnapshot() { return nickNameSnapshot; }
    public void setNickNameSnapshot(String nickNameSnapshot) { this.nickNameSnapshot = nickNameSnapshot; }
    public String getParticipantRole() { return participantRole; }
    public void setParticipantRole(String participantRole) { this.participantRole = participantRole; }
    public Long getAssignedBy() { return assignedBy; }
    public void setAssignedBy(Long assignedBy) { this.assignedBy = assignedBy; }
    public LocalDateTime getAssignedAt() { return assignedAt; }
    public void setAssignedAt(LocalDateTime assignedAt) { this.assignedAt = assignedAt; }
    public LocalDateTime getRevokedAt() { return revokedAt; }
    public void setRevokedAt(LocalDateTime revokedAt) { this.revokedAt = revokedAt; }
    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
