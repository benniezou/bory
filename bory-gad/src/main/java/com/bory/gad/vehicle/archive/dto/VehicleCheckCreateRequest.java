package com.bory.gad.vehicle.archive.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 车辆日常安全检查记录新增请求。 */
public class VehicleCheckCreateRequest {

    private Long companyId;

    private Long siteId;

    private Long vehicleId;

    /** PRE_USE/DAILY/PERIODIC/RETURN/OTHER */
    private String checkType;

    private LocalDateTime checkAt;

    private Long checkerId;

    private String checkerName;

    private BigDecimal mileageReading;

    private BigDecimal operatingHours;

    /** PASS/FAIL/CONDITIONAL */
    private String checkResult;

    /** 缺陷项数量，默认 0，必须 >= 0 */
    private Integer defectCount;

    /** 是否限制继续使用：0 否 / 1 是，默认 0 */
    private Integer vehicleRestricted;

    private String remark;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getSiteId() { return siteId; }
    public void setSiteId(Long siteId) { this.siteId = siteId; }
    public Long getVehicleId() { return vehicleId; }
    public void setVehicleId(Long vehicleId) { this.vehicleId = vehicleId; }
    public String getCheckType() { return checkType; }
    public void setCheckType(String checkType) { this.checkType = checkType; }
    public LocalDateTime getCheckAt() { return checkAt; }
    public void setCheckAt(LocalDateTime checkAt) { this.checkAt = checkAt; }
    public Long getCheckerId() { return checkerId; }
    public void setCheckerId(Long checkerId) { this.checkerId = checkerId; }
    public String getCheckerName() { return checkerName; }
    public void setCheckerName(String checkerName) { this.checkerName = checkerName; }
    public BigDecimal getMileageReading() { return mileageReading; }
    public void setMileageReading(BigDecimal mileageReading) { this.mileageReading = mileageReading; }
    public BigDecimal getOperatingHours() { return operatingHours; }
    public void setOperatingHours(BigDecimal operatingHours) { this.operatingHours = operatingHours; }
    public String getCheckResult() { return checkResult; }
    public void setCheckResult(String checkResult) { this.checkResult = checkResult; }
    public Integer getDefectCount() { return defectCount; }
    public void setDefectCount(Integer defectCount) { this.defectCount = defectCount; }
    public Integer getVehicleRestricted() { return vehicleRestricted; }
    public void setVehicleRestricted(Integer vehicleRestricted) { this.vehicleRestricted = vehicleRestricted; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
