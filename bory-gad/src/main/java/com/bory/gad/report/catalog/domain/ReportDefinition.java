package com.bory.gad.report.catalog.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/** GAD行政报表定义（gad_report_definition）。 */
@TableName("gad_report_definition")
public class ReportDefinition {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("report_code")
    private String reportCode;

    @TableField("report_name")
    private String reportName;

    @TableField("category_id")
    private Long categoryId;

    @TableField("report_type")
    private String reportType;

    @TableField("report_domain")
    private String reportDomain;

    @TableField("report_description")
    private String reportDescription;

    @TableField("dataset_id")
    private Long datasetId;

    @TableField("report_config")
    private String reportConfig;

    @TableField("default_parameters")
    private String defaultParameters;

    @TableField("default_sort_config")
    private String defaultSortConfig;

    @TableField("permission_code")
    private String permissionCode;

    @TableField("version")
    private Integer version;

    @TableField("report_status")
    private String reportStatus;

    @TableField("published_by")
    private Long publishedBy;

    @TableField("published_at")
    private LocalDateTime publishedAt;

    @TableField("created_by")
    private Long createdBy;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_by")
    private Long updatedBy;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getReportCode() { return reportCode; }
    public void setReportCode(String reportCode) { this.reportCode = reportCode; }
    public String getReportName() { return reportName; }
    public void setReportName(String reportName) { this.reportName = reportName; }
    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }
    public String getReportType() { return reportType; }
    public void setReportType(String reportType) { this.reportType = reportType; }
    public String getReportDomain() { return reportDomain; }
    public void setReportDomain(String reportDomain) { this.reportDomain = reportDomain; }
    public String getReportDescription() { return reportDescription; }
    public void setReportDescription(String reportDescription) { this.reportDescription = reportDescription; }
    public Long getDatasetId() { return datasetId; }
    public void setDatasetId(Long datasetId) { this.datasetId = datasetId; }
    public String getReportConfig() { return reportConfig; }
    public void setReportConfig(String reportConfig) { this.reportConfig = reportConfig; }
    public String getDefaultParameters() { return defaultParameters; }
    public void setDefaultParameters(String defaultParameters) { this.defaultParameters = defaultParameters; }
    public String getDefaultSortConfig() { return defaultSortConfig; }
    public void setDefaultSortConfig(String defaultSortConfig) { this.defaultSortConfig = defaultSortConfig; }
    public String getPermissionCode() { return permissionCode; }
    public void setPermissionCode(String permissionCode) { this.permissionCode = permissionCode; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public String getReportStatus() { return reportStatus; }
    public void setReportStatus(String reportStatus) { this.reportStatus = reportStatus; }
    public Long getPublishedBy() { return publishedBy; }
    public void setPublishedBy(Long publishedBy) { this.publishedBy = publishedBy; }
    public LocalDateTime getPublishedAt() { return publishedAt; }
    public void setPublishedAt(LocalDateTime publishedAt) { this.publishedAt = publishedAt; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public Long getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(Long updatedBy) { this.updatedBy = updatedBy; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
