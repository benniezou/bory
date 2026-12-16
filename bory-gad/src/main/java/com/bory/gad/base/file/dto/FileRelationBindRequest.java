package com.bory.gad.base.file.dto;

import java.util.List;

/** 公共附件绑定请求：为某业务对象批量绑定一组文件。 */
public class FileRelationBindRequest {

    private Long companyId;

    private String businessDomain;

    private String businessType;

    private Long businessId;

    private List<FileRelationItem> files;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getBusinessDomain() { return businessDomain; }
    public void setBusinessDomain(String businessDomain) { this.businessDomain = businessDomain; }
    public String getBusinessType() { return businessType; }
    public void setBusinessType(String businessType) { this.businessType = businessType; }
    public Long getBusinessId() { return businessId; }
    public void setBusinessId(Long businessId) { this.businessId = businessId; }
    public List<FileRelationItem> getFiles() { return files; }
    public void setFiles(List<FileRelationItem> files) { this.files = files; }
}
