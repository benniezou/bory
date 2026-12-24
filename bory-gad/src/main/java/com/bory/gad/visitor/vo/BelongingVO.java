package com.bory.gad.visitor.vo;

import java.util.List;

/** 携带物品出参（05.9）。 */
public class BelongingVO {

    private String id;


    private String appointmentId;

    private String checkinId;

    private String belongingNo;

    private String belongingType;

    private String belongingName;

    private String specification;

    private String serialNo;

    private String quantity;

    private String unitCode;

    private String entryStatus;

    private String approvalResult;

    private String approvedBy;

    private String approvedAt;

    private Boolean exitChecked;

    private String exitCheckedBy;

    private String exitCheckedAt;

    private String remark;

    private String createdBy;

    private String createdAt;

    private String updatedBy;

    private String updatedAt;

    private Integer version;

    private List<BelongingEventVO> events;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getAppointmentId() { return appointmentId; }
    public void setAppointmentId(String appointmentId) { this.appointmentId = appointmentId; }
    public String getCheckinId() { return checkinId; }
    public void setCheckinId(String checkinId) { this.checkinId = checkinId; }
    public String getBelongingNo() { return belongingNo; }
    public void setBelongingNo(String belongingNo) { this.belongingNo = belongingNo; }
    public String getBelongingType() { return belongingType; }
    public void setBelongingType(String belongingType) { this.belongingType = belongingType; }
    public String getBelongingName() { return belongingName; }
    public void setBelongingName(String belongingName) { this.belongingName = belongingName; }
    public String getSpecification() { return specification; }
    public void setSpecification(String specification) { this.specification = specification; }
    public String getSerialNo() { return serialNo; }
    public void setSerialNo(String serialNo) { this.serialNo = serialNo; }
    public String getQuantity() { return quantity; }
    public void setQuantity(String quantity) { this.quantity = quantity; }
    public String getUnitCode() { return unitCode; }
    public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
    public String getEntryStatus() { return entryStatus; }
    public void setEntryStatus(String entryStatus) { this.entryStatus = entryStatus; }
    public String getApprovalResult() { return approvalResult; }
    public void setApprovalResult(String approvalResult) { this.approvalResult = approvalResult; }
    public String getApprovedBy() { return approvedBy; }
    public void setApprovedBy(String approvedBy) { this.approvedBy = approvedBy; }
    public String getApprovedAt() { return approvedAt; }
    public void setApprovedAt(String approvedAt) { this.approvedAt = approvedAt; }
    public Boolean getExitChecked() { return exitChecked; }
    public void setExitChecked(Boolean exitChecked) { this.exitChecked = exitChecked; }
    public String getExitCheckedBy() { return exitCheckedBy; }
    public void setExitCheckedBy(String exitCheckedBy) { this.exitCheckedBy = exitCheckedBy; }
    public String getExitCheckedAt() { return exitCheckedAt; }
    public void setExitCheckedAt(String exitCheckedAt) { this.exitCheckedAt = exitCheckedAt; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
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
    public List<BelongingEventVO> getEvents() { return events; }
    public void setEvents(List<BelongingEventVO> events) { this.events = events; }
}
