package com.bory.gad.report.run.dto;

/** 报表运行结果文件分页查询条件。 */
public class ReportRunFileQuery {

    private Long companyId;
    private Long reportRunId;
    private String fileType;
    private String fileStatus;
    private long pageNum = 1L;
    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getReportRunId() { return reportRunId; }
    public void setReportRunId(Long reportRunId) { this.reportRunId = reportRunId; }
    public String getFileType() { return fileType; }
    public void setFileType(String fileType) { this.fileType = fileType; }
    public String getFileStatus() { return fileStatus; }
    public void setFileStatus(String fileStatus) { this.fileStatus = fileStatus; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
