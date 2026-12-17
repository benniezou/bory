package com.bory.gad.resource.category.vo;

/** 分类规则变更历史视图。 */
public class ResourceCategoryRuleHistoryVO {

    private String id;

    private String ruleId;

    private String categoryId;

    private Integer versionNo;

    private String beforeConfig;

    private String afterConfig;

    private String impactSnapshot;

    private String changeReason;

    private String operatorId;

    private String operatedAt;

    private String reviewerId;

    private String reviewedAt;

    private String reviewResult;

    private String reviewComment;

    private String createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getRuleId() { return ruleId; }
    public void setRuleId(String ruleId) { this.ruleId = ruleId; }
    public String getCategoryId() { return categoryId; }
    public void setCategoryId(String categoryId) { this.categoryId = categoryId; }
    public Integer getVersionNo() { return versionNo; }
    public void setVersionNo(Integer versionNo) { this.versionNo = versionNo; }
    public String getBeforeConfig() { return beforeConfig; }
    public void setBeforeConfig(String beforeConfig) { this.beforeConfig = beforeConfig; }
    public String getAfterConfig() { return afterConfig; }
    public void setAfterConfig(String afterConfig) { this.afterConfig = afterConfig; }
    public String getImpactSnapshot() { return impactSnapshot; }
    public void setImpactSnapshot(String impactSnapshot) { this.impactSnapshot = impactSnapshot; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
    public String getOperatorId() { return operatorId; }
    public void setOperatorId(String operatorId) { this.operatorId = operatorId; }
    public String getOperatedAt() { return operatedAt; }
    public void setOperatedAt(String operatedAt) { this.operatedAt = operatedAt; }
    public String getReviewerId() { return reviewerId; }
    public void setReviewerId(String reviewerId) { this.reviewerId = reviewerId; }
    public String getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(String reviewedAt) { this.reviewedAt = reviewedAt; }
    public String getReviewResult() { return reviewResult; }
    public void setReviewResult(String reviewResult) { this.reviewResult = reviewResult; }
    public String getReviewComment() { return reviewComment; }
    public void setReviewComment(String reviewComment) { this.reviewComment = reviewComment; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
