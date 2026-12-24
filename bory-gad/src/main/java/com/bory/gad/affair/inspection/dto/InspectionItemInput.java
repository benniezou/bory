package com.bory.gad.affair.inspection.dto;

/** 行政巡检项目录入行（批量维护巡检项目时使用）。 */
public class InspectionItemInput {

    /** 兼容旧请求字段：服务端仅用于识别整单替换时需保留编码的已有项目，新增项目由编号引擎自动生成。 */
    private String itemCode;

    private String itemName;

    private String itemDescription;

    private String valueRange;

    private String resultType;

    private Integer requiredFlag;

    private String failureSeverity;

    private Integer sortOrder;

    public String getItemCode() { return itemCode; }
    public void setItemCode(String itemCode) { this.itemCode = itemCode; }
    public String getItemName() { return itemName; }
    public void setItemName(String itemName) { this.itemName = itemName; }
    public String getItemDescription() { return itemDescription; }
    public void setItemDescription(String itemDescription) { this.itemDescription = itemDescription; }
    public String getValueRange() { return valueRange; }
    public void setValueRange(String valueRange) { this.valueRange = valueRange; }
    public String getResultType() { return resultType; }
    public void setResultType(String resultType) { this.resultType = resultType; }
    public Integer getRequiredFlag() { return requiredFlag; }
    public void setRequiredFlag(Integer requiredFlag) { this.requiredFlag = requiredFlag; }
    public String getFailureSeverity() { return failureSeverity; }
    public void setFailureSeverity(String failureSeverity) { this.failureSeverity = failureSeverity; }
    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
}
