package com.bory.gad.vehicle.archive.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** 车辆年检记录新增请求。 */
public class VehicleInspectionCreateRequest {

    private Long companyId;

    private Long siteId;

    private Long vehicleId;

    /** ANNUAL/SAFETY/EMISSION/SPECIAL/OTHER */
    private String inspectionType;

    private LocalDate inspectionDate;

    private LocalDate nextInspectionDate;

    private String inspectionOrg;

    /** PASS/FAIL/CONDITIONAL */
    private String inspectionResult;

    private BigDecimal inspectionFee;

    private String currencyCode;

    private String defectDescription;

    /** NOT_REQUIRED/PENDING/COMPLETED */
    private String rectificationStatus;

    private Long fileRelationId;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getSiteId() { return siteId; }
    public void setSiteId(Long siteId) { this.siteId = siteId; }
    public Long getVehicleId() { return vehicleId; }
    public void setVehicleId(Long vehicleId) { this.vehicleId = vehicleId; }
    public String getInspectionType() { return inspectionType; }
    public void setInspectionType(String inspectionType) { this.inspectionType = inspectionType; }
    public LocalDate getInspectionDate() { return inspectionDate; }
    public void setInspectionDate(LocalDate inspectionDate) { this.inspectionDate = inspectionDate; }
    public LocalDate getNextInspectionDate() { return nextInspectionDate; }
    public void setNextInspectionDate(LocalDate nextInspectionDate) { this.nextInspectionDate = nextInspectionDate; }
    public String getInspectionOrg() { return inspectionOrg; }
    public void setInspectionOrg(String inspectionOrg) { this.inspectionOrg = inspectionOrg; }
    public String getInspectionResult() { return inspectionResult; }
    public void setInspectionResult(String inspectionResult) { this.inspectionResult = inspectionResult; }
    public BigDecimal getInspectionFee() { return inspectionFee; }
    public void setInspectionFee(BigDecimal inspectionFee) { this.inspectionFee = inspectionFee; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getDefectDescription() { return defectDescription; }
    public void setDefectDescription(String defectDescription) { this.defectDescription = defectDescription; }
    public String getRectificationStatus() { return rectificationStatus; }
    public void setRectificationStatus(String rectificationStatus) { this.rectificationStatus = rectificationStatus; }
    public Long getFileRelationId() { return fileRelationId; }
    public void setFileRelationId(Long fileRelationId) { this.fileRelationId = fileRelationId; }
}
