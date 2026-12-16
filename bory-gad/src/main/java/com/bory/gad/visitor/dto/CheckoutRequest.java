package com.bory.gad.visitor.dto;

import java.util.List;

/** 离厂登记请求（05.10 离厂登记）。 */
public class CheckoutRequest {

    private Long companyId;

    private Long checkinId;

    /** 离厂时间（可空，默认当前时间） */
    private String checkoutAt;

    private Long checkoutGateLocationId;

    /** MANUAL/CARD/DEVICE/QR/OTHER，空则 MANUAL */
    private String checkoutMethod;

    private Boolean passReturned;

    private Boolean belongingsChecked;

    private Boolean vehicleChecked;

    private Boolean hostConfirmed;

    private String exceptionNote;

    private String remark;

    private List<CheckoutCheckInput> checks;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getCheckinId() { return checkinId; }
    public void setCheckinId(Long checkinId) { this.checkinId = checkinId; }
    public String getCheckoutAt() { return checkoutAt; }
    public void setCheckoutAt(String checkoutAt) { this.checkoutAt = checkoutAt; }
    public Long getCheckoutGateLocationId() { return checkoutGateLocationId; }
    public void setCheckoutGateLocationId(Long checkoutGateLocationId) { this.checkoutGateLocationId = checkoutGateLocationId; }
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
    public String getExceptionNote() { return exceptionNote; }
    public void setExceptionNote(String exceptionNote) { this.exceptionNote = exceptionNote; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public List<CheckoutCheckInput> getChecks() { return checks; }
    public void setChecks(List<CheckoutCheckInput> checks) { this.checks = checks; }
}
