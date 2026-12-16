package com.bory.gad.purchase.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 报表导出留痕（表 gad_report_export_log，GAD-02.1.9 D05/G6）。
 *
 * <p>只追加，且必须同时存「筛选条件」与「数据范围快照」：只存筛选条件回答不了
 * 「他当时到底能看哪些公司」。
 */
@TableName("gad_report_export_log")
public class ReportExportLog implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    /** PR-01~PR-10 固定，新增自 PR-11 */
    @TableField("report_code")
    private String reportCode;

    @TableField("report_name")
    private String reportName;

    @TableField("exporter_id")
    private Long exporterId;

    @TableField("exporter_name")
    private String exporterName;

    @TableField("export_time")
    private LocalDateTime exportTime;

    @TableField("filter_json")
    private String filterJson;

    @TableField("scope_snapshot")
    private String scopeSnapshot;

    /** REALTIME / SNAPSHOT / PROVISIONAL */
    @TableField("data_basis")
    private String dataBasis;

    @TableField("period_key")
    private String periodKey;

    @TableField("row_count")
    private Integer rowCount;

    @TableField("file_id")
    private Long fileId;

    @TableField("file_name")
    private String fileName;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getReportCode() { return reportCode; }
    public void setReportCode(String reportCode) { this.reportCode = reportCode; }
    public String getReportName() { return reportName; }
    public void setReportName(String reportName) { this.reportName = reportName; }
    public Long getExporterId() { return exporterId; }
    public void setExporterId(Long exporterId) { this.exporterId = exporterId; }
    public String getExporterName() { return exporterName; }
    public void setExporterName(String exporterName) { this.exporterName = exporterName; }
    public LocalDateTime getExportTime() { return exportTime; }
    public void setExportTime(LocalDateTime exportTime) { this.exportTime = exportTime; }
    public String getFilterJson() { return filterJson; }
    public void setFilterJson(String filterJson) { this.filterJson = filterJson; }
    public String getScopeSnapshot() { return scopeSnapshot; }
    public void setScopeSnapshot(String scopeSnapshot) { this.scopeSnapshot = scopeSnapshot; }
    public String getDataBasis() { return dataBasis; }
    public void setDataBasis(String dataBasis) { this.dataBasis = dataBasis; }
    public String getPeriodKey() { return periodKey; }
    public void setPeriodKey(String periodKey) { this.periodKey = periodKey; }
    public Integer getRowCount() { return rowCount; }
    public void setRowCount(Integer rowCount) { this.rowCount = rowCount; }
    public Long getFileId() { return fileId; }
    public void setFileId(Long fileId) { this.fileId = fileId; }
    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }
}
