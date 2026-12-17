package com.bory.gad.affair.history.dto;

/** 行政事务档案附件解绑请求。 */
public class AffairFileUnbindRequest {

    private Long companyId;

    private String businessType;

    private Long businessId;

    private Long fileRelationId;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getBusinessType() { return businessType; }
    public void setBusinessType(String businessType) { this.businessType = businessType; }
    public Long getBusinessId() { return businessId; }
    public void setBusinessId(Long businessId) { this.businessId = businessId; }
    public Long getFileRelationId() { return fileRelationId; }
    public void setFileRelationId(Long fileRelationId) { this.fileRelationId = fileRelationId; }
}
