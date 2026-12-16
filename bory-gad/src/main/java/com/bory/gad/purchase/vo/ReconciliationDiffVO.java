package com.bory.gad.purchase.vo;

import java.util.List;
import java.util.Map;

/**
 * 对账差异出参（GAD-02.1.8 §11）。
 *
 * <p>periodKey 是差异归属期、currentPeriodKey 是当前滚动到的期间；
 * carryPeriods 连续超 3 期由服务端升级并自动生成异常工单（sourceType = RECONCILIATION_DIFF）。
 */
public class ReconciliationDiffVO {

    private String id;

    private String companyId;

    private String diffNo;

    private String periodKey;

    private String currentPeriodKey;

    /** PROCUREMENT_VS_ACCEPTANCE / ACCEPTANCE_VS_INVOICE / INVOICE_VS_PAYMENT / EXECUTION_MISSING。 */
    private String diffType;

    private String diffTypeName;

    private Map<String, Object> dimension;

    private String sourceBusinessType;

    private String sourceBusinessId;

    private String leftAmount;

    /** 财务侧缺失时为 null。 */
    private String rightAmount;

    private String diffAmount;

    private String currencyCode;

    /** OPEN / CARRY_FORWARD / PROCESSING / ESCALATED / CLOSED。 */
    private String status;

    private Integer carryPeriods;

    /** 是否已到升级阈值（前端提示「即将升级」）。 */
    private Boolean escalateWarning;

    private String handlerId;

    private String handlerName;

    private String escalatedAt;

    private String closeReason;

    private String closedBy;

    private String closedByName;

    private String closedAt;

    /** 关联异常工单（单向：工单 sourceType/sourceId 指回本差异）。 */
    private String exceptionId;

    private String exceptionNo;

    private String exceptionStatus;

    private String createdBy;

    private String createdAt;

    private String updatedBy;

    private String updatedAt;

    private Integer version;

    private List<String> availableActions;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getDiffNo() { return diffNo; }
    public void setDiffNo(String diffNo) { this.diffNo = diffNo; }
    public String getPeriodKey() { return periodKey; }
    public void setPeriodKey(String periodKey) { this.periodKey = periodKey; }
    public String getCurrentPeriodKey() { return currentPeriodKey; }
    public void setCurrentPeriodKey(String currentPeriodKey) { this.currentPeriodKey = currentPeriodKey; }
    public String getDiffType() { return diffType; }
    public void setDiffType(String diffType) { this.diffType = diffType; }
    public String getDiffTypeName() { return diffTypeName; }
    public void setDiffTypeName(String diffTypeName) { this.diffTypeName = diffTypeName; }
    public Map<String, Object> getDimension() { return dimension; }
    public void setDimension(Map<String, Object> dimension) { this.dimension = dimension; }
    public String getSourceBusinessType() { return sourceBusinessType; }
    public void setSourceBusinessType(String sourceBusinessType) { this.sourceBusinessType = sourceBusinessType; }
    public String getSourceBusinessId() { return sourceBusinessId; }
    public void setSourceBusinessId(String sourceBusinessId) { this.sourceBusinessId = sourceBusinessId; }
    public String getLeftAmount() { return leftAmount; }
    public void setLeftAmount(String leftAmount) { this.leftAmount = leftAmount; }
    public String getRightAmount() { return rightAmount; }
    public void setRightAmount(String rightAmount) { this.rightAmount = rightAmount; }
    public String getDiffAmount() { return diffAmount; }
    public void setDiffAmount(String diffAmount) { this.diffAmount = diffAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Integer getCarryPeriods() { return carryPeriods; }
    public void setCarryPeriods(Integer carryPeriods) { this.carryPeriods = carryPeriods; }
    public Boolean getEscalateWarning() { return escalateWarning; }
    public void setEscalateWarning(Boolean escalateWarning) { this.escalateWarning = escalateWarning; }
    public String getHandlerId() { return handlerId; }
    public void setHandlerId(String handlerId) { this.handlerId = handlerId; }
    public String getHandlerName() { return handlerName; }
    public void setHandlerName(String handlerName) { this.handlerName = handlerName; }
    public String getEscalatedAt() { return escalatedAt; }
    public void setEscalatedAt(String escalatedAt) { this.escalatedAt = escalatedAt; }
    public String getCloseReason() { return closeReason; }
    public void setCloseReason(String closeReason) { this.closeReason = closeReason; }
    public String getClosedBy() { return closedBy; }
    public void setClosedBy(String closedBy) { this.closedBy = closedBy; }
    public String getClosedByName() { return closedByName; }
    public void setClosedByName(String closedByName) { this.closedByName = closedByName; }
    public String getClosedAt() { return closedAt; }
    public void setClosedAt(String closedAt) { this.closedAt = closedAt; }
    public String getExceptionId() { return exceptionId; }
    public void setExceptionId(String exceptionId) { this.exceptionId = exceptionId; }
    public String getExceptionNo() { return exceptionNo; }
    public void setExceptionNo(String exceptionNo) { this.exceptionNo = exceptionNo; }
    public String getExceptionStatus() { return exceptionStatus; }
    public void setExceptionStatus(String exceptionStatus) { this.exceptionStatus = exceptionStatus; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public List<String> getAvailableActions() { return availableActions; }
    public void setAvailableActions(List<String> availableActions) { this.availableActions = availableActions; }
}
