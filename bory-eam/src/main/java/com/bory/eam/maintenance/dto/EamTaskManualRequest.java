package com.bory.eam.maintenance.dto;

/** EAM 保养工单手动创建请求。 */
public class EamTaskManualRequest {

    private Long planId;
    private Long planEquipmentId;
    private Long standardId;
    private Long equipmentId;
    private String maintenanceType;
    private String triggerSource;
    private String triggerValueSnapshot;
    private String assignedUserId;
    private String assignedUserName;
    private String plannedStartAt;
    private String plannedFinishAt;
    private Integer requireShutdown;
    private String generationKey;
    private String remark;

    public Long getPlanId() { return planId; }
    public void setPlanId(Long planId) { this.planId = planId; }
    public Long getPlanEquipmentId() { return planEquipmentId; }
    public void setPlanEquipmentId(Long planEquipmentId) { this.planEquipmentId = planEquipmentId; }
    public Long getStandardId() { return standardId; }
    public void setStandardId(Long standardId) { this.standardId = standardId; }
    public Long getEquipmentId() { return equipmentId; }
    public void setEquipmentId(Long equipmentId) { this.equipmentId = equipmentId; }
    public String getMaintenanceType() { return maintenanceType; }
    public void setMaintenanceType(String maintenanceType) { this.maintenanceType = maintenanceType; }
    public String getTriggerSource() { return triggerSource; }
    public void setTriggerSource(String triggerSource) { this.triggerSource = triggerSource; }
    public String getTriggerValueSnapshot() { return triggerValueSnapshot; }
    public void setTriggerValueSnapshot(String triggerValueSnapshot) { this.triggerValueSnapshot = triggerValueSnapshot; }
    public String getAssignedUserId() { return assignedUserId; }
    public void setAssignedUserId(String assignedUserId) { this.assignedUserId = assignedUserId; }
    public String getAssignedUserName() { return assignedUserName; }
    public void setAssignedUserName(String assignedUserName) { this.assignedUserName = assignedUserName; }
    public String getPlannedStartAt() { return plannedStartAt; }
    public void setPlannedStartAt(String plannedStartAt) { this.plannedStartAt = plannedStartAt; }
    public String getPlannedFinishAt() { return plannedFinishAt; }
    public void setPlannedFinishAt(String plannedFinishAt) { this.plannedFinishAt = plannedFinishAt; }
    public Integer getRequireShutdown() { return requireShutdown; }
    public void setRequireShutdown(Integer requireShutdown) { this.requireShutdown = requireShutdown; }
    public String getGenerationKey() { return generationKey; }
    public void setGenerationKey(String generationKey) { this.generationKey = generationKey; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
