package com.bory.gad.visitor.vo;

/** 通行证地点授权出参。 */
public class VisitorPassLocationVO {

    private String id;

    private String passId;

    private String locationId;

    private String accessType;

    private String validFrom;

    private String validTo;

    private String remark;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getPassId() { return passId; }
    public void setPassId(String passId) { this.passId = passId; }
    public String getLocationId() { return locationId; }
    public void setLocationId(String locationId) { this.locationId = locationId; }
    public String getAccessType() { return accessType; }
    public void setAccessType(String accessType) { this.accessType = accessType; }
    public String getValidFrom() { return validFrom; }
    public void setValidFrom(String validFrom) { this.validFrom = validFrom; }
    public String getValidTo() { return validTo; }
    public void setValidTo(String validTo) { this.validTo = validTo; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
