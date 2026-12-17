package com.bory.gad.report.catalog.vo;

/** 报表版本历史视图（append-only 快照）。 */
public class ReportDefinitionVersionVO {

    private String id;
    private String reportId;
    private Integer versionNo;
    private String reportConfig;
    private String parameterConfig;
    private String datasetId;
    private String changeReason;
    private String publishedBy;
    private String publishedAt;
    private String createdBy;
    private String createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getReportId() { return reportId; }
    public void setReportId(String reportId) { this.reportId = reportId; }
    public Integer getVersionNo() { return versionNo; }
    public void setVersionNo(Integer versionNo) { this.versionNo = versionNo; }
    public String getReportConfig() { return reportConfig; }
    public void setReportConfig(String reportConfig) { this.reportConfig = reportConfig; }
    public String getParameterConfig() { return parameterConfig; }
    public void setParameterConfig(String parameterConfig) { this.parameterConfig = parameterConfig; }
    public String getDatasetId() { return datasetId; }
    public void setDatasetId(String datasetId) { this.datasetId = datasetId; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
    public String getPublishedBy() { return publishedBy; }
    public void setPublishedBy(String publishedBy) { this.publishedBy = publishedBy; }
    public String getPublishedAt() { return publishedAt; }
    public void setPublishedAt(String publishedAt) { this.publishedAt = publishedAt; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
