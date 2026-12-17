package com.bory.gad.dorm.inspection.dto;

/** 宿舍检查结果明细分页查询（必须指定检查记录ID）。 */
public class DormInspectionResultQuery {

    private Long companyId;
    private Long inspectionId;
    private String resultValue;
    private Integer rectificationRequired;
    private String keyword;
    private long pageNum = 1L;
    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getInspectionId() { return inspectionId; }
    public void setInspectionId(Long inspectionId) { this.inspectionId = inspectionId; }
    public String getResultValue() { return resultValue; }
    public void setResultValue(String resultValue) { this.resultValue = resultValue; }
    public Integer getRectificationRequired() { return rectificationRequired; }
    public void setRectificationRequired(Integer rectificationRequired) { this.rectificationRequired = rectificationRequired; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
