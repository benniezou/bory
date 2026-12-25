package com.bory.eam.inspection.dto;

import java.util.List;

/** 巡检标准保存请求（基础信息 + 内联项次）。 */
public class InspStandardSaveRequest {

    private String templateName;
    private String objectType;
    private String categoryCode;
    private String formStyle;
    private String status;
    private String description;
    private Integer versionNo;
    private List<InspStandardItemInput> items;

    public String getTemplateName() { return templateName; }
    public void setTemplateName(String templateName) { this.templateName = templateName; }
    public String getObjectType() { return objectType; }
    public void setObjectType(String objectType) { this.objectType = objectType; }
    public String getCategoryCode() { return categoryCode; }
    public void setCategoryCode(String categoryCode) { this.categoryCode = categoryCode; }
    public String getFormStyle() { return formStyle; }
    public void setFormStyle(String formStyle) { this.formStyle = formStyle; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public Integer getVersionNo() { return versionNo; }
    public void setVersionNo(Integer versionNo) { this.versionNo = versionNo; }
    public List<InspStandardItemInput> getItems() { return items; }
    public void setItems(List<InspStandardItemInput> items) { this.items = items; }
}
