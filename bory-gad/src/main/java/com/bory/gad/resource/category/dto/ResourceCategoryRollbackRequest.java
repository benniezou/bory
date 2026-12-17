package com.bory.gad.resource.category.dto;

/** 办公资源分类版本回退请求。 */
public class ResourceCategoryRollbackRequest {

    private Integer targetVersionNo;

    private String actionReason;

    public Integer getTargetVersionNo() { return targetVersionNo; }
    public void setTargetVersionNo(Integer targetVersionNo) { this.targetVersionNo = targetVersionNo; }
    public String getActionReason() { return actionReason; }
    public void setActionReason(String actionReason) { this.actionReason = actionReason; }
}
