package com.bory.gad.resource.category.dto;

/** 属性字段列表查询条件。 */
public class ResourceAttributeFieldQuery {

    /** 所属属性模板ID（必填） */
    private Long templateId;

    /** 公司ID（模板为公司级时用于归属校验） */
    private Long companyId;

    private String fieldType;

    /** ACTIVE/DISABLED */
    private String status;

    /** 匹配属性编码/属性名称 */
    private String keyword;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getTemplateId() { return templateId; }
    public void setTemplateId(Long templateId) { this.templateId = templateId; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getFieldType() { return fieldType; }
    public void setFieldType(String fieldType) { this.fieldType = fieldType; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
