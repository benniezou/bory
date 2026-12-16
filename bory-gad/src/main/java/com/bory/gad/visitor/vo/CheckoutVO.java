package com.bory.gad.visitor.vo;

import java.util.List;

/** 离厂登记出参（05.10）。checkinNo/visitorName/organizationName 由到访登记补齐。 */
public class CheckoutVO {

    private String id;

    private String companyId;

    private String checkoutNo;

    private String checkinId;

    private String checkinNo;

    private String visitorId;

    private String visitorName;

    private String organizationName;

    private String checkoutAt;

    private String checkoutGateLocationId;

    private String checkoutMethod;

    private Boolean passReturned;

    private Boolean belongingsChecked;

    private Boolean vehicleChecked;

    private Boolean hostConfirmed;

    private String checkoutOperatorId;

    private String checkoutResult;

    private String exceptionNote;

    private String remark;

    private String createdAt;

    private String updatedBy;

    private String updatedAt;

    private Integer version;

    private List<CheckoutCheckVO> checks;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getCheckoutNo() { return checkoutNo; }
    public void setCheckoutNo(String checkoutNo) { this.checkoutNo = checkoutNo; }
    public String getCheckinId() { return checkinId; }
    public void setCheckinId(String checkinId) { this.checkinId = checkinId; }
    public String getCheckinNo() { return checkinNo; }
    public void setCheckinNo(String checkinNo) { this.checkinNo = checkinNo; }
    public String getVisitorId() { return visitorId; }
    public void setVisitorId(String visitorId) { this.visitorId = visitorId; }
    public String getVisitorName() { return visitorName; }
    public void setVisitorName(String visitorName) { this.visitorName = visitorName; }
    public String getOrganizationName() { return organizationName; }
    public void setOrganizationName(String organizationName) { this.organizationName = organizationName; }
    public String getCheckoutAt() { return checkoutAt; }
    public void setCheckoutAt(String checkoutAt) { this.checkoutAt = checkoutAt; }
    public String getCheckoutGateLocationId() { return checkoutGateLocationId; }
    public void setCheckoutGateLocationId(String checkoutGateLocationId) { this.checkoutGateLocationId = checkoutGateLocationId; }
    public String getCheckoutMethod() { return checkoutMethod; }
    public void setCheckoutMethod(String checkoutMethod) { this.checkoutMethod = checkoutMethod; }
    public Boolean getPassReturned() { return passReturned; }
    public void setPassReturned(Boolean passReturned) { this.passReturned = passReturned; }
    public Boolean getBelongingsChecked() { return belongingsChecked; }
    public void setBelongingsChecked(Boolean belongingsChecked) { this.belongingsChecked = belongingsChecked; }
    public Boolean getVehicleChecked() { return vehicleChecked; }
    public void setVehicleChecked(Boolean vehicleChecked) { this.vehicleChecked = vehicleChecked; }
    public Boolean getHostConfirmed() { return hostConfirmed; }
    public void setHostConfirmed(Boolean hostConfirmed) { this.hostConfirmed = hostConfirmed; }
    public String getCheckoutOperatorId() { return checkoutOperatorId; }
    public void setCheckoutOperatorId(String checkoutOperatorId) { this.checkoutOperatorId = checkoutOperatorId; }
    public String getCheckoutResult() { return checkoutResult; }
    public void setCheckoutResult(String checkoutResult) { this.checkoutResult = checkoutResult; }
    public String getExceptionNote() { return exceptionNote; }
    public void setExceptionNote(String exceptionNote) { this.exceptionNote = exceptionNote; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public List<CheckoutCheckVO> getChecks() { return checks; }
    public void setChecks(List<CheckoutCheckVO> checks) { this.checks = checks; }
}
