package com.bory.gad.visitor.dto;

/** 访客导入批次列表查询条件。 */
public class VisitorImportQuery {


    /** 批次状态 */
    private String status;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
