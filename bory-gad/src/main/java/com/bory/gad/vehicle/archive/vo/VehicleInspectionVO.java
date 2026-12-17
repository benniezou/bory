package com.bory.gad.vehicle.archive.vo;

/** 车辆年检记录视图。 */
public class VehicleInspectionVO {

    private String id;

    private String companyId;

    private String siteId;

    private String vehicleId;

    private String inspectionType;

    private String inspectionDate;

    private String nextInspectionDate;

    private String inspectionOrg;

    private String inspectionResult;

    private String inspectionFee;

    private String currencyCode;

    private String defectDescription;

    private String rectificationStatus;

    private String fileRelationId;

    private String operatorId;

    private String createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getSiteId() { return siteId; }
    public void setSiteId(String siteId) { this.siteId = siteId; }
    public String getVehicleId() { return vehicleId; }
    public void setVehicleId(String vehicleId) { this.vehicleId = vehicleId; }
    public String getInspectionType() { return inspectionType; }
    public void setInspectionType(String inspectionType) { this.inspectionType = inspectionType; }
    public String getInspectionDate() { return inspectionDate; }
    public void setInspectionDate(String inspectionDate) { this.inspectionDate = inspectionDate; }
    public String getNextInspectionDate() { return nextInspectionDate; }
    public void setNextInspectionDate(String nextInspectionDate) { this.nextInspectionDate = nextInspectionDate; }
    public String getInspectionOrg() { return inspectionOrg; }
    public void setInspectionOrg(String inspectionOrg) { this.inspectionOrg = inspectionOrg; }
    public String getInspectionResult() { return inspectionResult; }
    public void setInspectionResult(String inspectionResult) { this.inspectionResult = inspectionResult; }
    public String getInspectionFee() { return inspectionFee; }
    public void setInspectionFee(String inspectionFee) { this.inspectionFee = inspectionFee; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getDefectDescription() { return defectDescription; }
    public void setDefectDescription(String defectDescription) { this.defectDescription = defectDescription; }
    public String getRectificationStatus() { return rectificationStatus; }
    public void setRectificationStatus(String rectificationStatus) { this.rectificationStatus = rectificationStatus; }
    public String getFileRelationId() { return fileRelationId; }
    public void setFileRelationId(String fileRelationId) { this.fileRelationId = fileRelationId; }
    public String getOperatorId() { return operatorId; }
    public void setOperatorId(String operatorId) { this.operatorId = operatorId; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
