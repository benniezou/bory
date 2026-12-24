package com.bory.gad.resource.usage.vo;

/** 办公资源维护项目明细视图。 */
public class ResourceMaintenanceLineVO {

    private String id;
    private String maintenanceId;
    private Integer lineNo;
    private String itemCode;
    private String itemName;
    private String standardDesc;
    private String resultDesc;
    private String resultStatus;
    private String costAmount;
    private String remark;
    private String createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getMaintenanceId() { return maintenanceId; }
    public void setMaintenanceId(String maintenanceId) { this.maintenanceId = maintenanceId; }
    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }
    public String getItemCode() { return itemCode; }
    public void setItemCode(String itemCode) { this.itemCode = itemCode; }
    public String getItemName() { return itemName; }
    public void setItemName(String itemName) { this.itemName = itemName; }
    public String getStandardDesc() { return standardDesc; }
    public void setStandardDesc(String standardDesc) { this.standardDesc = standardDesc; }
    public String getResultDesc() { return resultDesc; }
    public void setResultDesc(String resultDesc) { this.resultDesc = resultDesc; }
    public String getResultStatus() { return resultStatus; }
    public void setResultStatus(String resultStatus) { this.resultStatus = resultStatus; }
    public String getCostAmount() { return costAmount; }
    public void setCostAmount(String costAmount) { this.costAmount = costAmount; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
