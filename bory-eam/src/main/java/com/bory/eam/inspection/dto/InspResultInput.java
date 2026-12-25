package com.bory.eam.inspection.dto;

import java.math.BigDecimal;
import java.util.List;

/** 巡检任务结果行输入。 */
public class InspResultInput {

    private Long taskItemId;
    private String resultStatus;
    private String valueJson;
    private String valueText;
    private BigDecimal numericValue;
    private Integer isAbnormal;
    private String abnormalLevel;
    private String abnormalReason;
    private String remark;
    private BigDecimal latitude;
    private BigDecimal longitude;
    private BigDecimal locationAccuracy;
    private List<Long> fileIds;

    public Long getTaskItemId() { return taskItemId; }
    public void setTaskItemId(Long taskItemId) { this.taskItemId = taskItemId; }
    public String getResultStatus() { return resultStatus; }
    public void setResultStatus(String resultStatus) { this.resultStatus = resultStatus; }
    public String getValueJson() { return valueJson; }
    public void setValueJson(String valueJson) { this.valueJson = valueJson; }
    public String getValueText() { return valueText; }
    public void setValueText(String valueText) { this.valueText = valueText; }
    public BigDecimal getNumericValue() { return numericValue; }
    public void setNumericValue(BigDecimal numericValue) { this.numericValue = numericValue; }
    public Integer getIsAbnormal() { return isAbnormal; }
    public void setIsAbnormal(Integer isAbnormal) { this.isAbnormal = isAbnormal; }
    public String getAbnormalLevel() { return abnormalLevel; }
    public void setAbnormalLevel(String abnormalLevel) { this.abnormalLevel = abnormalLevel; }
    public String getAbnormalReason() { return abnormalReason; }
    public void setAbnormalReason(String abnormalReason) { this.abnormalReason = abnormalReason; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public BigDecimal getLatitude() { return latitude; }
    public void setLatitude(BigDecimal latitude) { this.latitude = latitude; }
    public BigDecimal getLongitude() { return longitude; }
    public void setLongitude(BigDecimal longitude) { this.longitude = longitude; }
    public BigDecimal getLocationAccuracy() { return locationAccuracy; }
    public void setLocationAccuracy(BigDecimal locationAccuracy) { this.locationAccuracy = locationAccuracy; }
    public List<Long> getFileIds() { return fileIds; }
    public void setFileIds(List<Long> fileIds) { this.fileIds = fileIds; }
}
