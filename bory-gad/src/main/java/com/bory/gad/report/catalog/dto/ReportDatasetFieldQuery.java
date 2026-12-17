package com.bory.gad.report.catalog.dto;

/** 报表数据集字段分页查询条件（字段白名单归属数据集，按数据集隔离）。 */
public class ReportDatasetFieldQuery {

    /** 查询上下文公司，用于校验数据集访问范围；为空时仅可访问集团级数据集。 */
    private Long companyId;

    private Long datasetId;

    private String fieldType;

    private String fieldRole;

    private String fieldStatus;

    private Integer isSensitive;

    private String keyword;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getDatasetId() { return datasetId; }
    public void setDatasetId(Long datasetId) { this.datasetId = datasetId; }
    public String getFieldType() { return fieldType; }
    public void setFieldType(String fieldType) { this.fieldType = fieldType; }
    public String getFieldRole() { return fieldRole; }
    public void setFieldRole(String fieldRole) { this.fieldRole = fieldRole; }
    public String getFieldStatus() { return fieldStatus; }
    public void setFieldStatus(String fieldStatus) { this.fieldStatus = fieldStatus; }
    public Integer getIsSensitive() { return isSensitive; }
    public void setIsSensitive(Integer isSensitive) { this.isSensitive = isSensitive; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
