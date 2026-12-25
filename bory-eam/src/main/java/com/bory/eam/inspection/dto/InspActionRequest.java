package com.bory.eam.inspection.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** 统一引擎短请求体：动作参数/手动任务/生成范围/文件等。 */
public class InspActionRequest {

    private String targetStatus;
    private String reason;
    private String remark;
    private Long assigneeId;
    private String assigneeName;
    private Long responsibleDepartmentId;
    private String responsibleDepartmentName;
    private Long responsibleUserId;
    private String responsibleUserName;
    private Long reviewerUserId;
    private String reviewerUserName;
    private String dueAt;
    private String dueChangeReason;
    private String requirement;
    private String measure;
    private String completionDescription;
    private String reviewResult;
    private String reviewRemark;
    private Long fileId;
    private Long reviewId;
    private String fileRole;
    private String fileName;
    private List<Long> fileIds;
    private String targetObjectType;
    private Long objectId;
    private String objectType;
    private String businessDomain;
    private String itemUsage;
    private Long templateId;
    private LocalDate scheduledDate;
    private LocalDate startDate;
    private LocalDate endDate;
    private String executionSlot;
    private String taskCode;
    private List<Long> itemIds;
    private Long planId;
    private Long standardId;
    private Long equipmentId;
    private Long planEquipmentId;
    private Long maintenanceTaskId;
    private Long maintenanceTaskItemId;
    private String triggerSource;
    private String triggerValueSnapshot;
    private String workSummary;
    private String findings;
    private Integer followUpRequired;
    private String resultStatus;
    private String executionResult;
    private String operationResult;
    private String operationRemark;
    private Integer actualMinutes;
    private String equipmentSnapshot;
    private Long materialId;
    private String materialCode;
    private String materialName;
    private String specification;
    private Long warehouseId;
    private java.math.BigDecimal quantity;
    private String unit;
    private java.math.BigDecimal unitCost;
    private String issueStatus;
    private Long inventoryTransactionId;
    private Long employeeId;
    private String employeeName;
    private String laborRole;
    private String workStartAt;
    private String workEndAt;
    private Integer laborMinutes;
    private java.math.BigDecimal hourlyRate;
    private String maintenanceType;
    private String taskStatus;
    private Integer shutdown;
    private java.math.BigDecimal actualRunHours;
    private java.math.BigDecimal actualProductionQty;
    private Integer actualRunHoursProvided;
    private String windowStartAt;
    private String windowEndAt;
    private String itemStatus;
    private Map<String, Object> extra;

    public String getTargetStatus() { return targetStatus; }
    public void setTargetStatus(String targetStatus) { this.targetStatus = targetStatus; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Long getAssigneeId() { return assigneeId; }
    public void setAssigneeId(Long assigneeId) { this.assigneeId = assigneeId; }
    public String getAssigneeName() { return assigneeName; }
    public void setAssigneeName(String assigneeName) { this.assigneeName = assigneeName; }
    public Long getResponsibleDepartmentId() { return responsibleDepartmentId; }
    public void setResponsibleDepartmentId(Long responsibleDepartmentId) { this.responsibleDepartmentId = responsibleDepartmentId; }
    public String getResponsibleDepartmentName() { return responsibleDepartmentName; }
    public void setResponsibleDepartmentName(String responsibleDepartmentName) { this.responsibleDepartmentName = responsibleDepartmentName; }
    public Long getResponsibleUserId() { return responsibleUserId; }
    public void setResponsibleUserId(Long responsibleUserId) { this.responsibleUserId = responsibleUserId; }
    public String getResponsibleUserName() { return responsibleUserName; }
    public void setResponsibleUserName(String responsibleUserName) { this.responsibleUserName = responsibleUserName; }
    public Long getReviewerUserId() { return reviewerUserId; }
    public void setReviewerUserId(Long reviewerUserId) { this.reviewerUserId = reviewerUserId; }
    public String getReviewerUserName() { return reviewerUserName; }
    public void setReviewerUserName(String reviewerUserName) { this.reviewerUserName = reviewerUserName; }
    public String getDueAt() { return dueAt; }
    public void setDueAt(String dueAt) { this.dueAt = dueAt; }
    public String getDueChangeReason() { return dueChangeReason; }
    public void setDueChangeReason(String dueChangeReason) { this.dueChangeReason = dueChangeReason; }
    public String getRequirement() { return requirement; }
    public void setRequirement(String requirement) { this.requirement = requirement; }
    public String getMeasure() { return measure; }
    public void setMeasure(String measure) { this.measure = measure; }
    public String getCompletionDescription() { return completionDescription; }
    public void setCompletionDescription(String completionDescription) { this.completionDescription = completionDescription; }
    public String getReviewResult() { return reviewResult; }
    public void setReviewResult(String reviewResult) { this.reviewResult = reviewResult; }
    public String getReviewRemark() { return reviewRemark; }
    public void setReviewRemark(String reviewRemark) { this.reviewRemark = reviewRemark; }
    public Long getFileId() { return fileId; }
    public void setFileId(Long fileId) { this.fileId = fileId; }
    public Long getReviewId() { return reviewId; }
    public void setReviewId(Long reviewId) { this.reviewId = reviewId; }
    public String getFileRole() { return fileRole; }
    public void setFileRole(String fileRole) { this.fileRole = fileRole; }
    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }
    public List<Long> getFileIds() { return fileIds; }
    public void setFileIds(List<Long> fileIds) { this.fileIds = fileIds; }
    public String getTargetObjectType() { return targetObjectType; }
    public void setTargetObjectType(String targetObjectType) { this.targetObjectType = targetObjectType; }
    public Long getObjectId() { return objectId; }
    public void setObjectId(Long objectId) { this.objectId = objectId; }
    public String getObjectType() { return objectType; }
    public void setObjectType(String objectType) { this.objectType = objectType; }
    public String getBusinessDomain() { return businessDomain; }
    public void setBusinessDomain(String businessDomain) { this.businessDomain = businessDomain; }
    public String getItemUsage() { return itemUsage; }
    public void setItemUsage(String itemUsage) { this.itemUsage = itemUsage; }
    public Long getTemplateId() { return templateId; }
    public void setTemplateId(Long templateId) { this.templateId = templateId; }
    public LocalDate getScheduledDate() { return scheduledDate; }
    public void setScheduledDate(LocalDate scheduledDate) { this.scheduledDate = scheduledDate; }
    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }
    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }
    public String getExecutionSlot() { return executionSlot; }
    public void setExecutionSlot(String executionSlot) { this.executionSlot = executionSlot; }
    public String getTaskCode() { return taskCode; }
    public void setTaskCode(String taskCode) { this.taskCode = taskCode; }
    public List<Long> getItemIds() { return itemIds; }
    public void setItemIds(List<Long> itemIds) { this.itemIds = itemIds; }
    public Long getPlanId() { return planId; }
    public void setPlanId(Long planId) { this.planId = planId; }
    public Long getStandardId() { return standardId; }
    public void setStandardId(Long standardId) { this.standardId = standardId; }
    public Long getEquipmentId() { return equipmentId; }
    public void setEquipmentId(Long equipmentId) { this.equipmentId = equipmentId; }
    public Long getPlanEquipmentId() { return planEquipmentId; }
    public void setPlanEquipmentId(Long planEquipmentId) { this.planEquipmentId = planEquipmentId; }
    public Long getMaintenanceTaskId() { return maintenanceTaskId; }
    public void setMaintenanceTaskId(Long maintenanceTaskId) { this.maintenanceTaskId = maintenanceTaskId; }
    public Long getMaintenanceTaskItemId() { return maintenanceTaskItemId; }
    public void setMaintenanceTaskItemId(Long maintenanceTaskItemId) { this.maintenanceTaskItemId = maintenanceTaskItemId; }
    public String getTriggerSource() { return triggerSource; }
    public void setTriggerSource(String triggerSource) { this.triggerSource = triggerSource; }
    public String getTriggerValueSnapshot() { return triggerValueSnapshot; }
    public void setTriggerValueSnapshot(String triggerValueSnapshot) { this.triggerValueSnapshot = triggerValueSnapshot; }
    public String getWorkSummary() { return workSummary; }
    public void setWorkSummary(String workSummary) { this.workSummary = workSummary; }
    public String getFindings() { return findings; }
    public void setFindings(String findings) { this.findings = findings; }
    public Integer getFollowUpRequired() { return followUpRequired; }
    public void setFollowUpRequired(Integer followUpRequired) { this.followUpRequired = followUpRequired; }
    public String getResultStatus() { return resultStatus; }
    public void setResultStatus(String resultStatus) { this.resultStatus = resultStatus; }
    public String getExecutionResult() { return executionResult; }
    public void setExecutionResult(String executionResult) { this.executionResult = executionResult; }
    public String getOperationResult() { return operationResult; }
    public void setOperationResult(String operationResult) { this.operationResult = operationResult; }
    public String getOperationRemark() { return operationRemark; }
    public void setOperationRemark(String operationRemark) { this.operationRemark = operationRemark; }
    public Integer getActualMinutes() { return actualMinutes; }
    public void setActualMinutes(Integer actualMinutes) { this.actualMinutes = actualMinutes; }
    public String getEquipmentSnapshot() { return equipmentSnapshot; }
    public void setEquipmentSnapshot(String equipmentSnapshot) { this.equipmentSnapshot = equipmentSnapshot; }
    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }
    public String getMaterialCode() { return materialCode; }
    public void setMaterialCode(String materialCode) { this.materialCode = materialCode; }
    public String getMaterialName() { return materialName; }
    public void setMaterialName(String materialName) { this.materialName = materialName; }
    public String getSpecification() { return specification; }
    public void setSpecification(String specification) { this.specification = specification; }
    public Long getWarehouseId() { return warehouseId; }
    public void setWarehouseId(Long warehouseId) { this.warehouseId = warehouseId; }
    public java.math.BigDecimal getQuantity() { return quantity; }
    public void setQuantity(java.math.BigDecimal quantity) { this.quantity = quantity; }
    public String getUnit() { return unit; }
    public void setUnit(String unit) { this.unit = unit; }
    public java.math.BigDecimal getUnitCost() { return unitCost; }
    public void setUnitCost(java.math.BigDecimal unitCost) { this.unitCost = unitCost; }
    public String getIssueStatus() { return issueStatus; }
    public void setIssueStatus(String issueStatus) { this.issueStatus = issueStatus; }
    public Long getInventoryTransactionId() { return inventoryTransactionId; }
    public void setInventoryTransactionId(Long inventoryTransactionId) { this.inventoryTransactionId = inventoryTransactionId; }
    public Long getEmployeeId() { return employeeId; }
    public void setEmployeeId(Long employeeId) { this.employeeId = employeeId; }
    public String getEmployeeName() { return employeeName; }
    public void setEmployeeName(String employeeName) { this.employeeName = employeeName; }
    public String getLaborRole() { return laborRole; }
    public void setLaborRole(String laborRole) { this.laborRole = laborRole; }
    public String getWorkStartAt() { return workStartAt; }
    public void setWorkStartAt(String workStartAt) { this.workStartAt = workStartAt; }
    public String getWorkEndAt() { return workEndAt; }
    public void setWorkEndAt(String workEndAt) { this.workEndAt = workEndAt; }
    public Integer getLaborMinutes() { return laborMinutes; }
    public void setLaborMinutes(Integer laborMinutes) { this.laborMinutes = laborMinutes; }
    public java.math.BigDecimal getHourlyRate() { return hourlyRate; }
    public void setHourlyRate(java.math.BigDecimal hourlyRate) { this.hourlyRate = hourlyRate; }
    public String getMaintenanceType() { return maintenanceType; }
    public void setMaintenanceType(String maintenanceType) { this.maintenanceType = maintenanceType; }
    public String getTaskStatus() { return taskStatus; }
    public void setTaskStatus(String taskStatus) { this.taskStatus = taskStatus; }
    public Integer getShutdown() { return shutdown; }
    public void setShutdown(Integer shutdown) { this.shutdown = shutdown; }
    public java.math.BigDecimal getActualRunHours() { return actualRunHours; }
    public void setActualRunHours(java.math.BigDecimal actualRunHours) { this.actualRunHours = actualRunHours; }
    public java.math.BigDecimal getActualProductionQty() { return actualProductionQty; }
    public void setActualProductionQty(java.math.BigDecimal actualProductionQty) { this.actualProductionQty = actualProductionQty; }
    public Integer getActualRunHoursProvided() { return actualRunHoursProvided; }
    public void setActualRunHoursProvided(Integer actualRunHoursProvided) { this.actualRunHoursProvided = actualRunHoursProvided; }
    public String getWindowStartAt() { return windowStartAt; }
    public void setWindowStartAt(String windowStartAt) { this.windowStartAt = windowStartAt; }
    public String getWindowEndAt() { return windowEndAt; }
    public void setWindowEndAt(String windowEndAt) { this.windowEndAt = windowEndAt; }
    public String getItemStatus() { return itemStatus; }
    public void setItemStatus(String itemStatus) { this.itemStatus = itemStatus; }
    public Map<String, Object> getExtra() { return extra; }
    public void setExtra(Map<String, Object> extra) { this.extra = extra; }
}
