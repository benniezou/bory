package com.bory.gad.resource.archive.vo;

import java.util.List;

/** 资源形态转换单视图（含转换明细）。 */
public class ResourceConversionVO {

    private String id;

    private String companyId;

    private String conversionNo;

    private String sourceResourceId;

    private String sourceMode;

    private String targetMode;

    private String sourceQty;

    private String targetQty;

    private String conversionReason;

    private String status;

    private String applicantId;

    private String reviewerId;

    private String reviewedAt;

    private String reviewResult;

    private String completedAt;

    private String createdAt;

    private List<ResourceConversionLineVO> lines;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getConversionNo() { return conversionNo; }
    public void setConversionNo(String conversionNo) { this.conversionNo = conversionNo; }
    public String getSourceResourceId() { return sourceResourceId; }
    public void setSourceResourceId(String sourceResourceId) { this.sourceResourceId = sourceResourceId; }
    public String getSourceMode() { return sourceMode; }
    public void setSourceMode(String sourceMode) { this.sourceMode = sourceMode; }
    public String getTargetMode() { return targetMode; }
    public void setTargetMode(String targetMode) { this.targetMode = targetMode; }
    public String getSourceQty() { return sourceQty; }
    public void setSourceQty(String sourceQty) { this.sourceQty = sourceQty; }
    public String getTargetQty() { return targetQty; }
    public void setTargetQty(String targetQty) { this.targetQty = targetQty; }
    public String getConversionReason() { return conversionReason; }
    public void setConversionReason(String conversionReason) { this.conversionReason = conversionReason; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getApplicantId() { return applicantId; }
    public void setApplicantId(String applicantId) { this.applicantId = applicantId; }
    public String getReviewerId() { return reviewerId; }
    public void setReviewerId(String reviewerId) { this.reviewerId = reviewerId; }
    public String getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(String reviewedAt) { this.reviewedAt = reviewedAt; }
    public String getReviewResult() { return reviewResult; }
    public void setReviewResult(String reviewResult) { this.reviewResult = reviewResult; }
    public String getCompletedAt() { return completedAt; }
    public void setCompletedAt(String completedAt) { this.completedAt = completedAt; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public List<ResourceConversionLineVO> getLines() { return lines; }
    public void setLines(List<ResourceConversionLineVO> lines) { this.lines = lines; }
}
