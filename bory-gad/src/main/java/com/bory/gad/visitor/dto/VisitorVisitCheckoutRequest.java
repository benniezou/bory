package com.bory.gad.visitor.dto;

/** 统一来访管理：离访登记请求。 */
public class VisitorVisitCheckoutRequest {

    private Integer version;

    private Long checkoutGateLocationId;

    private String checkoutMethod;

    private Boolean passReturned;

    private Boolean belongingsChecked;

    private Boolean vehicleChecked;

    private Boolean hostConfirmed;

    private String checkoutResult;

    private String exceptionNote;

    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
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
    public String getCheckoutResult() { return checkoutResult; }
    public void setCheckoutResult(String checkoutResult) { this.checkoutResult = checkoutResult; }
    public String getExceptionNote() { return exceptionNote; }
    public void setExceptionNote(String exceptionNote) { this.exceptionNote = exceptionNote; }
}
