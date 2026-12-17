package com.bory.gad.vehicle.safety.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 叉车运行完成请求（结束累计运行小时必填且不小于开始值）。 */
public class ForkliftOperationCompleteRequest {

    private LocalDateTime endAt;

    private BigDecimal endOperatingHours;

    private Long workLocationId;

    private String workDescription;

    private Integer abnormalFlag;

    private String abnormalDescription;

    public LocalDateTime getEndAt() { return endAt; }
    public void setEndAt(LocalDateTime endAt) { this.endAt = endAt; }
    public BigDecimal getEndOperatingHours() { return endOperatingHours; }
    public void setEndOperatingHours(BigDecimal endOperatingHours) { this.endOperatingHours = endOperatingHours; }
    public Long getWorkLocationId() { return workLocationId; }
    public void setWorkLocationId(Long workLocationId) { this.workLocationId = workLocationId; }
    public String getWorkDescription() { return workDescription; }
    public void setWorkDescription(String workDescription) { this.workDescription = workDescription; }
    public Integer getAbnormalFlag() { return abnormalFlag; }
    public void setAbnormalFlag(Integer abnormalFlag) { this.abnormalFlag = abnormalFlag; }
    public String getAbnormalDescription() { return abnormalDescription; }
    public void setAbnormalDescription(String abnormalDescription) { this.abnormalDescription = abnormalDescription; }
}
