package com.bory.gad.visitor.dto;

/** 访客导出任务列表查询条件。 */
public class VisitorExportQuery {


    /** 导出状态 */
    private String exportStatus;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public String getExportStatus() { return exportStatus; }
    public void setExportStatus(String exportStatus) { this.exportStatus = exportStatus; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
