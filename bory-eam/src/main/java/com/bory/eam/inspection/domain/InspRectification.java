package com.bory.eam.inspection.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import java.io.Serializable;
import java.time.LocalDateTime;

/** 统一巡检引擎表 insp_rectification 实体（由权威 DDL 生成，字段与列一一对应）。 */
@TableName("insp_rectification")
public class InspRectification implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id; // 雪花主键
    @TableField("rectification_code")
    private String rectificationCode; // 整改编号
    @TableField("business_domain")
    private String businessDomain; // 业务域：ADM/EAM
    @TableField("source_type")
    private String sourceType; // 来源类型：INSPECTION→insp_task；MAINTENANCE→eam_maintenance_task
    @TableField("source_task_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sourceTaskId; // 来源任务ID：INSPECTION=insp_task.id；MAINTENANCE=eam_maintenance_t
    @TableField("source_task_item_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sourceTaskItemId; // 来源项目ID：INSPECTION=insp_task_item.id；MAINTENANCE=eam_maintena
    @TableField("source_result_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sourceResultId; // 来源结果ID：INSPECTION=insp_result.id；MAINTENANCE=eam_maintenance
    @TableField("item_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long itemId; // 项目ID，insp_item.id
    @TableField("item_code_snapshot")
    private String itemCodeSnapshot; // 项目编码快照
    @TableField("item_name_snapshot")
    private String itemNameSnapshot; // 项目名称快照
    @TableField("object_type")
    private String objectType; // 对象类型：LOCATION→site.id / EQUIPMENT→md_equipment.id
    @TableField("object_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long objectId; // 对象ID：LOCATION=site.id；EQUIPMENT=md_equipment.id
    @TableField("object_code_snapshot")
    private String objectCodeSnapshot; // 对象编码快照
    @TableField("object_name_snapshot")
    private String objectNameSnapshot; // 对象名称快照
    @TableField("object_location_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long objectLocationId; // 对象所在地点ID，site.id
    @TableField("object_location_name_snapshot")
    private String objectLocationNameSnapshot; // 对象所在地点名称快照
    @TableField("abnormal_level")
    private String abnormalLevel; // 异常级别：LOW/MEDIUM/HIGH
    @TableField("abnormal_title")
    private String abnormalTitle; // 异常标题
    @TableField("abnormal_description")
    private String abnormalDescription; // 异常描述
    @TableField("responsible_department_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long responsibleDepartmentId; // 责任部门ID
    @TableField("responsible_department_name_snapshot")
    private String responsibleDepartmentNameSnapshot; // 责任部门名称快照
    @TableField("responsible_user_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long responsibleUserId; // 整改责任人ID
    @TableField("responsible_user_name_snapshot")
    private String responsibleUserNameSnapshot; // 整改责任人姓名快照
    @TableField("reviewer_user_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long reviewerUserId; // 复查人ID
    @TableField("reviewer_user_name_snapshot")
    private String reviewerUserNameSnapshot; // 复查人姓名快照
    @TableField("original_due_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime originalDueAt; // 原定截止时间
    @TableField("current_due_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime currentDueAt; // 当前截止时间
    @TableField("due_change_reason")
    private String dueChangeReason; // 延期原因
    @TableField("rectification_requirement")
    private String rectificationRequirement; // 整改要求
    @TableField("rectification_measure")
    private String rectificationMeasure; // 整改措施
    @TableField("completion_description")
    private String completionDescription; // 整改完成说明
    @TableField("rectification_status")
    private String rectificationStatus; // 状态：PENDING/IN_PROGRESS/PENDING_REVIEW/CLOSED/CANCELLED
    @TableField("previous_rectification_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long previousRectificationId; // 上次同对象同项目整改ID
    @TableField("linked_repair_order_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long linkedRepairOrderId; // 关联维修工单ID，md_equipment_repair.id
    @TableField("assigned_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime assignedAt; // 分派时间
    @TableField("submitted_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime submittedAt; // 整改完成提交时间
    @TableField("closed_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime closedAt; // 复查通过关闭时间
    @TableField("cancelled_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime cancelledAt; // 取消时间
    @TableField("cancel_reason")
    private String cancelReason; // 取消原因
    @TableField("create_by")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long createBy; // 创建人ID
    @TableField("create_time")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime; // 创建时间
    @TableField("update_by")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long updateBy; // 更新人ID
    @TableField("update_time")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime; // 更新时间

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getRectificationCode() {
        return rectificationCode;
    }

    public void setRectificationCode(String rectificationCode) {
        this.rectificationCode = rectificationCode;
    }

    public String getBusinessDomain() {
        return businessDomain;
    }

    public void setBusinessDomain(String businessDomain) {
        this.businessDomain = businessDomain;
    }

    public String getSourceType() {
        return sourceType;
    }

    public void setSourceType(String sourceType) {
        this.sourceType = sourceType;
    }

    public Long getSourceTaskId() {
        return sourceTaskId;
    }

    public void setSourceTaskId(Long sourceTaskId) {
        this.sourceTaskId = sourceTaskId;
    }

    public Long getSourceTaskItemId() {
        return sourceTaskItemId;
    }

    public void setSourceTaskItemId(Long sourceTaskItemId) {
        this.sourceTaskItemId = sourceTaskItemId;
    }

    public Long getSourceResultId() {
        return sourceResultId;
    }

    public void setSourceResultId(Long sourceResultId) {
        this.sourceResultId = sourceResultId;
    }

    public Long getItemId() {
        return itemId;
    }

    public void setItemId(Long itemId) {
        this.itemId = itemId;
    }

    public String getItemCodeSnapshot() {
        return itemCodeSnapshot;
    }

    public void setItemCodeSnapshot(String itemCodeSnapshot) {
        this.itemCodeSnapshot = itemCodeSnapshot;
    }

    public String getItemNameSnapshot() {
        return itemNameSnapshot;
    }

    public void setItemNameSnapshot(String itemNameSnapshot) {
        this.itemNameSnapshot = itemNameSnapshot;
    }

    public String getObjectType() {
        return objectType;
    }

    public void setObjectType(String objectType) {
        this.objectType = objectType;
    }

    public Long getObjectId() {
        return objectId;
    }

    public void setObjectId(Long objectId) {
        this.objectId = objectId;
    }

    public String getObjectCodeSnapshot() {
        return objectCodeSnapshot;
    }

    public void setObjectCodeSnapshot(String objectCodeSnapshot) {
        this.objectCodeSnapshot = objectCodeSnapshot;
    }

    public String getObjectNameSnapshot() {
        return objectNameSnapshot;
    }

    public void setObjectNameSnapshot(String objectNameSnapshot) {
        this.objectNameSnapshot = objectNameSnapshot;
    }

    public Long getObjectLocationId() {
        return objectLocationId;
    }

    public void setObjectLocationId(Long objectLocationId) {
        this.objectLocationId = objectLocationId;
    }

    public String getObjectLocationNameSnapshot() {
        return objectLocationNameSnapshot;
    }

    public void setObjectLocationNameSnapshot(String objectLocationNameSnapshot) {
        this.objectLocationNameSnapshot = objectLocationNameSnapshot;
    }

    public String getAbnormalLevel() {
        return abnormalLevel;
    }

    public void setAbnormalLevel(String abnormalLevel) {
        this.abnormalLevel = abnormalLevel;
    }

    public String getAbnormalTitle() {
        return abnormalTitle;
    }

    public void setAbnormalTitle(String abnormalTitle) {
        this.abnormalTitle = abnormalTitle;
    }

    public String getAbnormalDescription() {
        return abnormalDescription;
    }

    public void setAbnormalDescription(String abnormalDescription) {
        this.abnormalDescription = abnormalDescription;
    }

    public Long getResponsibleDepartmentId() {
        return responsibleDepartmentId;
    }

    public void setResponsibleDepartmentId(Long responsibleDepartmentId) {
        this.responsibleDepartmentId = responsibleDepartmentId;
    }

    public String getResponsibleDepartmentNameSnapshot() {
        return responsibleDepartmentNameSnapshot;
    }

    public void setResponsibleDepartmentNameSnapshot(String responsibleDepartmentNameSnapshot) {
        this.responsibleDepartmentNameSnapshot = responsibleDepartmentNameSnapshot;
    }

    public Long getResponsibleUserId() {
        return responsibleUserId;
    }

    public void setResponsibleUserId(Long responsibleUserId) {
        this.responsibleUserId = responsibleUserId;
    }

    public String getResponsibleUserNameSnapshot() {
        return responsibleUserNameSnapshot;
    }

    public void setResponsibleUserNameSnapshot(String responsibleUserNameSnapshot) {
        this.responsibleUserNameSnapshot = responsibleUserNameSnapshot;
    }

    public Long getReviewerUserId() {
        return reviewerUserId;
    }

    public void setReviewerUserId(Long reviewerUserId) {
        this.reviewerUserId = reviewerUserId;
    }

    public String getReviewerUserNameSnapshot() {
        return reviewerUserNameSnapshot;
    }

    public void setReviewerUserNameSnapshot(String reviewerUserNameSnapshot) {
        this.reviewerUserNameSnapshot = reviewerUserNameSnapshot;
    }

    public LocalDateTime getOriginalDueAt() {
        return originalDueAt;
    }

    public void setOriginalDueAt(LocalDateTime originalDueAt) {
        this.originalDueAt = originalDueAt;
    }

    public LocalDateTime getCurrentDueAt() {
        return currentDueAt;
    }

    public void setCurrentDueAt(LocalDateTime currentDueAt) {
        this.currentDueAt = currentDueAt;
    }

    public String getDueChangeReason() {
        return dueChangeReason;
    }

    public void setDueChangeReason(String dueChangeReason) {
        this.dueChangeReason = dueChangeReason;
    }

    public String getRectificationRequirement() {
        return rectificationRequirement;
    }

    public void setRectificationRequirement(String rectificationRequirement) {
        this.rectificationRequirement = rectificationRequirement;
    }

    public String getRectificationMeasure() {
        return rectificationMeasure;
    }

    public void setRectificationMeasure(String rectificationMeasure) {
        this.rectificationMeasure = rectificationMeasure;
    }

    public String getCompletionDescription() {
        return completionDescription;
    }

    public void setCompletionDescription(String completionDescription) {
        this.completionDescription = completionDescription;
    }

    public String getRectificationStatus() {
        return rectificationStatus;
    }

    public void setRectificationStatus(String rectificationStatus) {
        this.rectificationStatus = rectificationStatus;
    }

    public Long getPreviousRectificationId() {
        return previousRectificationId;
    }

    public void setPreviousRectificationId(Long previousRectificationId) {
        this.previousRectificationId = previousRectificationId;
    }

    public Long getLinkedRepairOrderId() {
        return linkedRepairOrderId;
    }

    public void setLinkedRepairOrderId(Long linkedRepairOrderId) {
        this.linkedRepairOrderId = linkedRepairOrderId;
    }

    public LocalDateTime getAssignedAt() {
        return assignedAt;
    }

    public void setAssignedAt(LocalDateTime assignedAt) {
        this.assignedAt = assignedAt;
    }

    public LocalDateTime getSubmittedAt() {
        return submittedAt;
    }

    public void setSubmittedAt(LocalDateTime submittedAt) {
        this.submittedAt = submittedAt;
    }

    public LocalDateTime getClosedAt() {
        return closedAt;
    }

    public void setClosedAt(LocalDateTime closedAt) {
        this.closedAt = closedAt;
    }

    public LocalDateTime getCancelledAt() {
        return cancelledAt;
    }

    public void setCancelledAt(LocalDateTime cancelledAt) {
        this.cancelledAt = cancelledAt;
    }

    public String getCancelReason() {
        return cancelReason;
    }

    public void setCancelReason(String cancelReason) {
        this.cancelReason = cancelReason;
    }

    public Long getCreateBy() {
        return createBy;
    }

    public void setCreateBy(Long createBy) {
        this.createBy = createBy;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }

    public Long getUpdateBy() {
        return updateBy;
    }

    public void setUpdateBy(Long updateBy) {
        this.updateBy = updateBy;
    }

    public LocalDateTime getUpdateTime() {
        return updateTime;
    }

    public void setUpdateTime(LocalDateTime updateTime) {
        this.updateTime = updateTime;
    }
}
