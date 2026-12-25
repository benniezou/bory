package com.bory.eam.inspection.dto;

import java.util.List;

/** 手动创建巡检/点检任务请求。 */
public class InspManualTaskRequest {

    private String objectType;
    private Long objectId;
    private String businessDomain;
    private String itemUsage;
    private Long templateId;
    private String scheduledDate;
    private String scheduledAt;
    private String dueAt;
    private String assigneeId;
    private String assigneeName;
    private String departmentId;
    private String departmentName;
    private String executionSlot;
    private List<Long> itemIds;
    private String generationKey;
    private String remark;

    public String getObjectType() { return objectType; }
    public void setObjectType(String objectType) { this.objectType = objectType; }
    public Long getObjectId() { return objectId; }
    public void setObjectId(Long objectId) { this.objectId = objectId; }
    public String getBusinessDomain() { return businessDomain; }
    public void setBusinessDomain(String businessDomain) { this.businessDomain = businessDomain; }
    public String getItemUsage() { return itemUsage; }
    public void setItemUsage(String itemUsage) { this.itemUsage = itemUsage; }
    public Long getTemplateId() { return templateId; }
    public void setTemplateId(Long templateId) { this.templateId = templateId; }
    public String getScheduledDate() { return scheduledDate; }
    public void setScheduledDate(String scheduledDate) { this.scheduledDate = scheduledDate; }
    public String getScheduledAt() { return scheduledAt; }
    public void setScheduledAt(String scheduledAt) { this.scheduledAt = scheduledAt; }
    public String getDueAt() { return dueAt; }
    public void setDueAt(String dueAt) { this.dueAt = dueAt; }
    public String getAssigneeId() { return assigneeId; }
    public void setAssigneeId(String assigneeId) { this.assigneeId = assigneeId; }
    public String getAssigneeName() { return assigneeName; }
    public void setAssigneeName(String assigneeName) { this.assigneeName = assigneeName; }
    public String getDepartmentId() { return departmentId; }
    public void setDepartmentId(String departmentId) { this.departmentId = departmentId; }
    public String getDepartmentName() { return departmentName; }
    public void setDepartmentName(String departmentName) { this.departmentName = departmentName; }
    public String getExecutionSlot() { return executionSlot; }
    public void setExecutionSlot(String executionSlot) { this.executionSlot = executionSlot; }
    public List<Long> getItemIds() { return itemIds; }
    public void setItemIds(List<Long> itemIds) { this.itemIds = itemIds; }
    public String getGenerationKey() { return generationKey; }
    public void setGenerationKey(String generationKey) { this.generationKey = generationKey; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
