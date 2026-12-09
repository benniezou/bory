package com.bory.qms.domain.dto;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

import com.bory.qms.domain.QmInspectionPlan;
import com.bory.qms.domain.QmInspectionPlanItem;
import com.bory.qms.domain.QmInspectionPlanScope;
import com.bory.qms.domain.QmSamplingPlan;
import com.bory.qms.domain.QmSamplingRule;

/**
 * QMS 出入参 DTO（静态内嵌类，避免每表一组文件）
 *
 * @author bory
 * @date 2026-12-09
 */
public final class QmsDtos
{
    private QmsDtos()
    {
    }

    /** 抽样方案保存（主表 + 规则集） */
    public static class SamplingSaveDTO
    {
        private QmSamplingPlan plan;
        private List<QmSamplingRule> rules;

        public QmSamplingPlan getPlan() { return plan; }
        public void setPlan(QmSamplingPlan v) { this.plan = v; }
        public List<QmSamplingRule> getRules() { return rules; }
        public void setRules(List<QmSamplingRule> v) { this.rules = v; }
    }

    /** 检验方案保存（主表 + 适用范围 + 项目） */
    public static class PlanSaveDTO
    {
        private QmInspectionPlan plan;
        private List<QmInspectionPlanScope> scopes;
        private List<QmInspectionPlanItem> items;

        public QmInspectionPlan getPlan() { return plan; }
        public void setPlan(QmInspectionPlan v) { this.plan = v; }
        public List<QmInspectionPlanScope> getScopes() { return scopes; }
        public void setScopes(List<QmInspectionPlanScope> v) { this.scopes = v; }
        public List<QmInspectionPlanItem> getItems() { return items; }
        public void setItems(List<QmInspectionPlanItem> v) { this.items = v; }
    }

    /** 检验任务创建 */
    public static class TaskCreateDTO
    {
        private String inspectionType;
        private String sourceType;
        private Long sourceId;
        private Long sourceLineId;
        private String sourceNoSnapshot;
        private Long companyId;
        private Long siteId;
        private Long materialId;
        private String materialCodeSnapshot;
        private String materialNameSnapshot;
        private Long supplierId;
        private Long productionOrderId;
        private Long productionOperationId;
        private Long equipmentId;
        private Long warehouseId;
        private Long locationId;
        private String batchNo;
        private BigDecimal lotQty;
        private Long planId;
        private Long patrolScheduleId;
        private String priority;
        private Date plannedAt;
        private Date dueAt;
        private Long assignedTo;
        private Boolean autoHoldOnFail;

        public String getInspectionType() { return inspectionType; }
        public void setInspectionType(String v) { this.inspectionType = v; }
        public String getSourceType() { return sourceType; }
        public void setSourceType(String v) { this.sourceType = v; }
        public Long getSourceId() { return sourceId; }
        public void setSourceId(Long v) { this.sourceId = v; }
        public Long getSourceLineId() { return sourceLineId; }
        public void setSourceLineId(Long v) { this.sourceLineId = v; }
        public String getSourceNoSnapshot() { return sourceNoSnapshot; }
        public void setSourceNoSnapshot(String v) { this.sourceNoSnapshot = v; }
        public Long getCompanyId() { return companyId; }
        public void setCompanyId(Long v) { this.companyId = v; }
        public Long getSiteId() { return siteId; }
        public void setSiteId(Long v) { this.siteId = v; }
        public Long getMaterialId() { return materialId; }
        public void setMaterialId(Long v) { this.materialId = v; }
        public String getMaterialCodeSnapshot() { return materialCodeSnapshot; }
        public void setMaterialCodeSnapshot(String v) { this.materialCodeSnapshot = v; }
        public String getMaterialNameSnapshot() { return materialNameSnapshot; }
        public void setMaterialNameSnapshot(String v) { this.materialNameSnapshot = v; }
        public Long getSupplierId() { return supplierId; }
        public void setSupplierId(Long v) { this.supplierId = v; }
        public Long getProductionOrderId() { return productionOrderId; }
        public void setProductionOrderId(Long v) { this.productionOrderId = v; }
        public Long getProductionOperationId() { return productionOperationId; }
        public void setProductionOperationId(Long v) { this.productionOperationId = v; }
        public Long getEquipmentId() { return equipmentId; }
        public void setEquipmentId(Long v) { this.equipmentId = v; }
        public Long getWarehouseId() { return warehouseId; }
        public void setWarehouseId(Long v) { this.warehouseId = v; }
        public Long getLocationId() { return locationId; }
        public void setLocationId(Long v) { this.locationId = v; }
        public String getBatchNo() { return batchNo; }
        public void setBatchNo(String v) { this.batchNo = v; }
        public BigDecimal getLotQty() { return lotQty; }
        public void setLotQty(BigDecimal v) { this.lotQty = v; }
        public Long getPlanId() { return planId; }
        public void setPlanId(Long v) { this.planId = v; }
        public Long getPatrolScheduleId() { return patrolScheduleId; }
        public void setPatrolScheduleId(Long v) { this.patrolScheduleId = v; }
        public String getPriority() { return priority; }
        public void setPriority(String v) { this.priority = v; }
        public Date getPlannedAt() { return plannedAt; }
        public void setPlannedAt(Date v) { this.plannedAt = v; }
        public Date getDueAt() { return dueAt; }
        public void setDueAt(Date v) { this.dueAt = v; }
        public Long getAssignedTo() { return assignedTo; }
        public void setAssignedTo(Long v) { this.assignedTo = v; }
        public Boolean getAutoHoldOnFail() { return autoHoldOnFail; }
        public void setAutoHoldOnFail(Boolean v) { this.autoHoldOnFail = v; }
    }

    /** 实测结果录入（整单覆盖式保存当前样本） */
    public static class ResultSaveDTO
    {
        private Long orderId;
        private List<ResultEntry> results;

        public Long getOrderId() { return orderId; }
        public void setOrderId(Long v) { this.orderId = v; }
        public List<ResultEntry> getResults() { return results; }
        public void setResults(List<ResultEntry> v) { this.results = v; }
    }

    /** 单条样本结果 */
    public static class ResultEntry
    {
        private Long taskItemId;
        private Integer sampleNo;
        private BigDecimal resultNumeric;
        private String resultText;
        private String resultOption;
        private Integer resultBoolean;
        private String judgement;
        private String remark;
        private Long equipmentId;
        private Long calibrationRecordId;

        public Long getTaskItemId() { return taskItemId; }
        public void setTaskItemId(Long v) { this.taskItemId = v; }
        public Integer getSampleNo() { return sampleNo; }
        public void setSampleNo(Integer v) { this.sampleNo = v; }
        public BigDecimal getResultNumeric() { return resultNumeric; }
        public void setResultNumeric(BigDecimal v) { this.resultNumeric = v; }
        public String getResultText() { return resultText; }
        public void setResultText(String v) { this.resultText = v; }
        public String getResultOption() { return resultOption; }
        public void setResultOption(String v) { this.resultOption = v; }
        public Integer getResultBoolean() { return resultBoolean; }
        public void setResultBoolean(Integer v) { this.resultBoolean = v; }
        public String getJudgement() { return judgement; }
        public void setJudgement(String v) { this.judgement = v; }
        public String getRemark() { return remark; }
        public void setRemark(String v) { this.remark = v; }
        public Long getEquipmentId() { return equipmentId; }
        public void setEquipmentId(Long v) { this.equipmentId = v; }
        public Long getCalibrationRecordId() { return calibrationRecordId; }
        public void setCalibrationRecordId(Long v) { this.calibrationRecordId = v; }
    }

    /** 缺陷登记 */
    public static class DefectEntryDTO
    {
        private Long orderId;
        private Long taskItemId;
        private Long inspectionResultId;
        private Long defectCodeId;
        private BigDecimal defectQty;
        private String description;

        public Long getOrderId() { return orderId; }
        public void setOrderId(Long v) { this.orderId = v; }
        public Long getTaskItemId() { return taskItemId; }
        public void setTaskItemId(Long v) { this.taskItemId = v; }
        public Long getInspectionResultId() { return inspectionResultId; }
        public void setInspectionResultId(Long v) { this.inspectionResultId = v; }
        public Long getDefectCodeId() { return defectCodeId; }
        public void setDefectCodeId(Long v) { this.defectCodeId = v; }
        public BigDecimal getDefectQty() { return defectQty; }
        public void setDefectQty(BigDecimal v) { this.defectQty = v; }
        public String getDescription() { return description; }
        public void setDescription(String v) { this.description = v; }
    }

    /** 提交检验 */
    public static class OrderSubmitDTO
    {
        private BigDecimal inspectedQty;
        private BigDecimal passQty;
        private BigDecimal failQty;
        private String conclusion;

        public BigDecimal getInspectedQty() { return inspectedQty; }
        public void setInspectedQty(BigDecimal v) { this.inspectedQty = v; }
        public BigDecimal getPassQty() { return passQty; }
        public void setPassQty(BigDecimal v) { this.passQty = v; }
        public BigDecimal getFailQty() { return failQty; }
        public void setFailQty(BigDecimal v) { this.failQty = v; }
        public String getConclusion() { return conclusion; }
        public void setConclusion(String v) { this.conclusion = v; }
    }

    /** 质量判定（确认） */
    public static class OrderConfirmDTO
    {
        private String result;
        private String conclusion;

        public String getResult() { return result; }
        public void setResult(String v) { this.result = v; }
        public String getConclusion() { return conclusion; }
        public void setConclusion(String v) { this.conclusion = v; }
    }

    /** 复检发起 */
    public static class ReinspectDTO
    {
        private Long taskId;
        private String reason;

        public Long getTaskId() { return taskId; }
        public void setTaskId(Long v) { this.taskId = v; }
        public String getReason() { return reason; }
        public void setReason(String v) { this.reason = v; }
    }

    /** 手工登记不合格单 */
    public static class NcrCreateDTO
    {
        private String sourceType;
        private Long materialId;
        private String materialCodeSnapshot;
        private String materialNameSnapshot;
        private Long supplierId;
        private Long productionOrderId;
        private String batchNo;
        private BigDecimal affectedQty;
        private BigDecimal defectQty;
        private String defectLevel;
        private String defectDescription;
        private String rootCauseCategory;
        private String responsibleType;
        private Long responsibleId;
        private Boolean holdRequired;
        private String holdScope;
        private String inventoryRefType;
        private Long inventoryRefId;
        private Long warehouseId;
        private Long locationId;
        private BigDecimal holdQty;

        public String getSourceType() { return sourceType; }
        public void setSourceType(String v) { this.sourceType = v; }
        public Long getMaterialId() { return materialId; }
        public void setMaterialId(Long v) { this.materialId = v; }
        public String getMaterialCodeSnapshot() { return materialCodeSnapshot; }
        public void setMaterialCodeSnapshot(String v) { this.materialCodeSnapshot = v; }
        public String getMaterialNameSnapshot() { return materialNameSnapshot; }
        public void setMaterialNameSnapshot(String v) { this.materialNameSnapshot = v; }
        public Long getSupplierId() { return supplierId; }
        public void setSupplierId(Long v) { this.supplierId = v; }
        public Long getProductionOrderId() { return productionOrderId; }
        public void setProductionOrderId(Long v) { this.productionOrderId = v; }
        public String getBatchNo() { return batchNo; }
        public void setBatchNo(String v) { this.batchNo = v; }
        public BigDecimal getAffectedQty() { return affectedQty; }
        public void setAffectedQty(BigDecimal v) { this.affectedQty = v; }
        public BigDecimal getDefectQty() { return defectQty; }
        public void setDefectQty(BigDecimal v) { this.defectQty = v; }
        public String getDefectLevel() { return defectLevel; }
        public void setDefectLevel(String v) { this.defectLevel = v; }
        public String getDefectDescription() { return defectDescription; }
        public void setDefectDescription(String v) { this.defectDescription = v; }
        public String getRootCauseCategory() { return rootCauseCategory; }
        public void setRootCauseCategory(String v) { this.rootCauseCategory = v; }
        public String getResponsibleType() { return responsibleType; }
        public void setResponsibleType(String v) { this.responsibleType = v; }
        public Long getResponsibleId() { return responsibleId; }
        public void setResponsibleId(Long v) { this.responsibleId = v; }
        public Boolean getHoldRequired() { return holdRequired; }
        public void setHoldRequired(Boolean v) { this.holdRequired = v; }
        public String getHoldScope() { return holdScope; }
        public void setHoldScope(String v) { this.holdScope = v; }
        public String getInventoryRefType() { return inventoryRefType; }
        public void setInventoryRefType(String v) { this.inventoryRefType = v; }
        public Long getInventoryRefId() { return inventoryRefId; }
        public void setInventoryRefId(Long v) { this.inventoryRefId = v; }
        public Long getWarehouseId() { return warehouseId; }
        public void setWarehouseId(Long v) { this.warehouseId = v; }
        public Long getLocationId() { return locationId; }
        public void setLocationId(Long v) { this.locationId = v; }
        public BigDecimal getHoldQty() { return holdQty; }
        public void setHoldQty(BigDecimal v) { this.holdQty = v; }
    }

    /** 处置决定申请 */
    public static class DispositionCreateDTO
    {
        private Long ncrId;
        private String dispositionType;
        private BigDecimal dispositionQty;
        private String decisionReason;

        public Long getNcrId() { return ncrId; }
        public void setNcrId(Long v) { this.ncrId = v; }
        public String getDispositionType() { return dispositionType; }
        public void setDispositionType(String v) { this.dispositionType = v; }
        public BigDecimal getDispositionQty() { return dispositionQty; }
        public void setDispositionQty(BigDecimal v) { this.dispositionQty = v; }
        public String getDecisionReason() { return decisionReason; }
        public void setDecisionReason(String v) { this.decisionReason = v; }
    }

    /** 处置决定审批 */
    public static class DispositionApproveDTO
    {
        private Long dispositionId;
        private Boolean approved;
        private String remark;

        public Long getDispositionId() { return dispositionId; }
        public void setDispositionId(Long v) { this.dispositionId = v; }
        public Boolean getApproved() { return approved; }
        public void setApproved(Boolean v) { this.approved = v; }
        public String getRemark() { return remark; }
        public void setRemark(String v) { this.remark = v; }
    }

    /** 处置执行完成 */
    public static class ActionCompleteDTO
    {
        private Long actionId;
        private BigDecimal handledQty;
        private BigDecimal goodQty;
        private BigDecimal badQty;
        private String actionResult;
        private Long verificationOrderId;
        private Boolean needVerify;

        public Long getActionId() { return actionId; }
        public void setActionId(Long v) { this.actionId = v; }
        public BigDecimal getHandledQty() { return handledQty; }
        public void setHandledQty(BigDecimal v) { this.handledQty = v; }
        public BigDecimal getGoodQty() { return goodQty; }
        public void setGoodQty(BigDecimal v) { this.goodQty = v; }
        public BigDecimal getBadQty() { return badQty; }
        public void setBadQty(BigDecimal v) { this.badQty = v; }
        public String getActionResult() { return actionResult; }
        public void setActionResult(String v) { this.actionResult = v; }
        public Long getVerificationOrderId() { return verificationOrderId; }
        public void setVerificationOrderId(Long v) { this.verificationOrderId = v; }
        public Boolean getNeedVerify() { return needVerify; }
        public void setNeedVerify(Boolean v) { this.needVerify = v; }
    }

    /** 质量冻结创建 */
    public static class HoldCreateDTO
    {
        private Long ncrId;
        private String holdScope;
        private String inventoryRefType;
        private Long inventoryRefId;
        private Long materialId;
        private String batchNo;
        private Long warehouseId;
        private Long locationId;
        private BigDecimal holdQty;
        private String holdReason;

        public Long getNcrId() { return ncrId; }
        public void setNcrId(Long v) { this.ncrId = v; }
        public String getHoldScope() { return holdScope; }
        public void setHoldScope(String v) { this.holdScope = v; }
        public String getInventoryRefType() { return inventoryRefType; }
        public void setInventoryRefType(String v) { this.inventoryRefType = v; }
        public Long getInventoryRefId() { return inventoryRefId; }
        public void setInventoryRefId(Long v) { this.inventoryRefId = v; }
        public Long getMaterialId() { return materialId; }
        public void setMaterialId(Long v) { this.materialId = v; }
        public String getBatchNo() { return batchNo; }
        public void setBatchNo(String v) { this.batchNo = v; }
        public Long getWarehouseId() { return warehouseId; }
        public void setWarehouseId(Long v) { this.warehouseId = v; }
        public Long getLocationId() { return locationId; }
        public void setLocationId(Long v) { this.locationId = v; }
        public BigDecimal getHoldQty() { return holdQty; }
        public void setHoldQty(BigDecimal v) { this.holdQty = v; }
        public String getHoldReason() { return holdReason; }
        public void setHoldReason(String v) { this.holdReason = v; }
    }

    /** 冻结释放 */
    public static class HoldReleaseDTO
    {
        private Long holdId;
        private BigDecimal releaseQty;
        private String reason;

        public Long getHoldId() { return holdId; }
        public void setHoldId(Long v) { this.holdId = v; }
        public BigDecimal getReleaseQty() { return releaseQty; }
        public void setReleaseQty(BigDecimal v) { this.releaseQty = v; }
        public String getReason() { return reason; }
        public void setReason(String v) { this.reason = v; }
    }

    /** CAPA创建/修改 */
    public static class CapaCreateDTO
    {
        private String capaType;
        private String sourceType;
        private Long sourceId;
        private Long ncrId;
        private String title;
        private String problemDescription;
        private Long responsibleDeptId;
        private Long ownerId;
        private String priority;
        private Date targetDate;

        public String getCapaType() { return capaType; }
        public void setCapaType(String v) { this.capaType = v; }
        public String getSourceType() { return sourceType; }
        public void setSourceType(String v) { this.sourceType = v; }
        public Long getSourceId() { return sourceId; }
        public void setSourceId(Long v) { this.sourceId = v; }
        public Long getNcrId() { return ncrId; }
        public void setNcrId(Long v) { this.ncrId = v; }
        public String getTitle() { return title; }
        public void setTitle(String v) { this.title = v; }
        public String getProblemDescription() { return problemDescription; }
        public void setProblemDescription(String v) { this.problemDescription = v; }
        public Long getResponsibleDeptId() { return responsibleDeptId; }
        public void setResponsibleDeptId(Long v) { this.responsibleDeptId = v; }
        public Long getOwnerId() { return ownerId; }
        public void setOwnerId(Long v) { this.ownerId = v; }
        public String getPriority() { return priority; }
        public void setPriority(String v) { this.priority = v; }
        public Date getTargetDate() { return targetDate; }
        public void setTargetDate(Date v) { this.targetDate = v; }
    }

    /** CAPA措施 */
    public static class CapaActionDTO
    {
        private Long capaId;
        private String actionType;
        private String actionDescription;
        private Long ownerId;
        private Date plannedDate;

        public Long getCapaId() { return capaId; }
        public void setCapaId(Long v) { this.capaId = v; }
        public String getActionType() { return actionType; }
        public void setActionType(String v) { this.actionType = v; }
        public String getActionDescription() { return actionDescription; }
        public void setActionDescription(String v) { this.actionDescription = v; }
        public Long getOwnerId() { return ownerId; }
        public void setOwnerId(Long v) { this.ownerId = v; }
        public Date getPlannedDate() { return plannedDate; }
        public void setPlannedDate(Date v) { this.plannedDate = v; }
    }

    /** CAPA措施完成 */
    public static class CapaActionCompleteDTO
    {
        private Long capaActionId;
        private String completionEvidence;

        public Long getCapaActionId() { return capaActionId; }
        public void setCapaActionId(Long v) { this.capaActionId = v; }
        public String getCompletionEvidence() { return completionEvidence; }
        public void setCompletionEvidence(String v) { this.completionEvidence = v; }
    }

    /** CAPA验证 */
    public static class CapaVerifyDTO
    {
        private Long capaId;
        private String verificationMethod;
        private String verificationCriteria;
        private String verificationResult;
        private String verificationComment;
        private Date nextReviewDate;

        public Long getCapaId() { return capaId; }
        public void setCapaId(Long v) { this.capaId = v; }
        public String getVerificationMethod() { return verificationMethod; }
        public void setVerificationMethod(String v) { this.verificationMethod = v; }
        public String getVerificationCriteria() { return verificationCriteria; }
        public void setVerificationCriteria(String v) { this.verificationCriteria = v; }
        public String getVerificationResult() { return verificationResult; }
        public void setVerificationResult(String v) { this.verificationResult = v; }
        public String getVerificationComment() { return verificationComment; }
        public void setVerificationComment(String v) { this.verificationComment = v; }
        public Date getNextReviewDate() { return nextReviewDate; }
        public void setNextReviewDate(Date v) { this.nextReviewDate = v; }
    }

    /** 巡检排程生成 */
    public static class PatrolGenerateDTO
    {
        private Long ruleId;
        private Long productionOrderId;
        private Long productionOperationId;
        private Long equipmentId;
        private Date anchorAt;
        private Integer horizonHours;

        public Long getRuleId() { return ruleId; }
        public void setRuleId(Long v) { this.ruleId = v; }
        public Long getProductionOrderId() { return productionOrderId; }
        public void setProductionOrderId(Long v) { this.productionOrderId = v; }
        public Long getProductionOperationId() { return productionOperationId; }
        public void setProductionOperationId(Long v) { this.productionOperationId = v; }
        public Long getEquipmentId() { return equipmentId; }
        public void setEquipmentId(Long v) { this.equipmentId = v; }
        public Date getAnchorAt() { return anchorAt; }
        public void setAnchorAt(Date v) { this.anchorAt = v; }
        public Integer getHorizonHours() { return horizonHours; }
        public void setHorizonHours(Integer v) { this.horizonHours = v; }
    }

    /** 附件登记 */
    public static class AttachmentAddDTO
    {
        private String ownerType;
        private Long ownerId;
        private Long fileId;
        private String fileNameSnapshot;
        private String fileExtension;
        private Long fileSize;
        private String attachmentCategory;

        public String getOwnerType() { return ownerType; }
        public void setOwnerType(String v) { this.ownerType = v; }
        public Long getOwnerId() { return ownerId; }
        public void setOwnerId(Long v) { this.ownerId = v; }
        public Long getFileId() { return fileId; }
        public void setFileId(Long v) { this.fileId = v; }
        public String getFileNameSnapshot() { return fileNameSnapshot; }
        public void setFileNameSnapshot(String v) { this.fileNameSnapshot = v; }
        public String getFileExtension() { return fileExtension; }
        public void setFileExtension(String v) { this.fileExtension = v; }
        public Long getFileSize() { return fileSize; }
        public void setFileSize(Long v) { this.fileSize = v; }
        public String getAttachmentCategory() { return attachmentCategory; }
        public void setAttachmentCategory(String v) { this.attachmentCategory = v; }
    }
}
