package com.bory.gad.purchase.vo;

import java.util.List;

/** 盘点单视图。 */
public class StockCountVO {

    private String id;

    private String companyId;

    private String countNo;

    private String countType;

    private String countScope;

    private String locationId;

    private String categoryId;

    private String plannedAt;

    private String snapshotAt;

    private String status;

    private Integer freezeStock;

    private String ownerId;

    private String submittedBy;

    private String submittedAt;

    private String reviewerId;

    private String reviewedAt;

    private String reviewResult;

    private String reviewComment;

    private String postedAt;

    private String remark;

    private String createdBy;

    private String createdAt;

    private String updatedAt;

    private List<StockCountLineVO> lines;

    private List<String> availableActions;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getCountNo() { return countNo; }
    public void setCountNo(String countNo) { this.countNo = countNo; }
    public String getCountType() { return countType; }
    public void setCountType(String countType) { this.countType = countType; }
    public String getCountScope() { return countScope; }
    public void setCountScope(String countScope) { this.countScope = countScope; }
    public String getLocationId() { return locationId; }
    public void setLocationId(String locationId) { this.locationId = locationId; }
    public String getCategoryId() { return categoryId; }
    public void setCategoryId(String categoryId) { this.categoryId = categoryId; }
    public String getPlannedAt() { return plannedAt; }
    public void setPlannedAt(String plannedAt) { this.plannedAt = plannedAt; }
    public String getSnapshotAt() { return snapshotAt; }
    public void setSnapshotAt(String snapshotAt) { this.snapshotAt = snapshotAt; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Integer getFreezeStock() { return freezeStock; }
    public void setFreezeStock(Integer freezeStock) { this.freezeStock = freezeStock; }
    public String getOwnerId() { return ownerId; }
    public void setOwnerId(String ownerId) { this.ownerId = ownerId; }
    public String getSubmittedBy() { return submittedBy; }
    public void setSubmittedBy(String submittedBy) { this.submittedBy = submittedBy; }
    public String getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(String submittedAt) { this.submittedAt = submittedAt; }
    public String getReviewerId() { return reviewerId; }
    public void setReviewerId(String reviewerId) { this.reviewerId = reviewerId; }
    public String getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(String reviewedAt) { this.reviewedAt = reviewedAt; }
    public String getReviewResult() { return reviewResult; }
    public void setReviewResult(String reviewResult) { this.reviewResult = reviewResult; }
    public String getReviewComment() { return reviewComment; }
    public void setReviewComment(String reviewComment) { this.reviewComment = reviewComment; }
    public String getPostedAt() { return postedAt; }
    public void setPostedAt(String postedAt) { this.postedAt = postedAt; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
    public List<StockCountLineVO> getLines() { return lines; }
    public void setLines(List<StockCountLineVO> lines) { this.lines = lines; }
    public List<String> getAvailableActions() { return availableActions; }
    public void setAvailableActions(List<String> availableActions) { this.availableActions = availableActions; }
}
