package com.bory.gad.resource.category.dto;

/** 属性模板新增/修改请求。 */
public class ResourceAttributeTemplateUpsertRequest {

    private Long id;

    private String templateCode;

    private String templateName;

    /** GROUP/COMPANY */
    private String scopeType;

    private Long companyId;

    private String description;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getTemplateCode() { return templateCode; }
    public void setTemplateCode(String templateCode) { this.templateCode = templateCode; }
    public String getTemplateName() { return templateName; }
    public void setTemplateName(String templateName) { this.templateName = templateName; }
    public String getScopeType() { return scopeType; }
    public void setScopeType(String scopeType) { this.scopeType = scopeType; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
}
