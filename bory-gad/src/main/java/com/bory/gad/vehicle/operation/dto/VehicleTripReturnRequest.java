package com.bory.gad.vehicle.operation.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 车辆行程登记收车请求。 */
public class VehicleTripReturnRequest {

    private LocalDateTime actualReturnAt;

    private BigDecimal returnMileage;

    private BigDecimal returnOperatingHours;

    private Long returnLocationId;

    private String returnRemark;

    private Integer abnormalFlag;

    private String abnormalDescription;

    public LocalDateTime getActualReturnAt() { return actualReturnAt; }
    public void setActualReturnAt(LocalDateTime actualReturnAt) { this.actualReturnAt = actualReturnAt; }
    public BigDecimal getReturnMileage() { return returnMileage; }
    public void setReturnMileage(BigDecimal returnMileage) { this.returnMileage = returnMileage; }
    public BigDecimal getReturnOperatingHours() { return returnOperatingHours; }
    public void setReturnOperatingHours(BigDecimal returnOperatingHours) { this.returnOperatingHours = returnOperatingHours; }
    public Long getReturnLocationId() { return returnLocationId; }
    public void setReturnLocationId(Long returnLocationId) { this.returnLocationId = returnLocationId; }
    public String getReturnRemark() { return returnRemark; }
    public void setReturnRemark(String returnRemark) { this.returnRemark = returnRemark; }
    public Integer getAbnormalFlag() { return abnormalFlag; }
    public void setAbnormalFlag(Integer abnormalFlag) { this.abnormalFlag = abnormalFlag; }
    public String getAbnormalDescription() { return abnormalDescription; }
    public void setAbnormalDescription(String abnormalDescription) { this.abnormalDescription = abnormalDescription; }
}
