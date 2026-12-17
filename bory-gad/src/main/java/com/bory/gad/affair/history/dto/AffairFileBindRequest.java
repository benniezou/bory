package com.bory.gad.affair.history.dto;

/** 行政事务档案附件绑定请求。 */
public class AffairFileBindRequest {

    private Long companyId;

    private String businessType;

    private Long businessId;

    private Long fileRelationId;

    /** APPLICATION/PROOF/PHOTO/REPORT/CONTRACT/OTHER */
    private String fileCategory;

    /** 是否封面：0 否 1 是，默认 0 */
    private Integer isCover;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getBusinessType() { return businessType; }
    public void setBusinessType(String businessType) { this.businessType = businessType; }
    public Long getBusinessId() { return businessId; }
    public void setBusinessId(Long businessId) { this.businessId = businessId; }
    public Long getFileRelationId() { return fileRelationId; }
    public void setFileRelationId(Long fileRelationId) { this.fileRelationId = fileRelationId; }
    public String getFileCategory() { return fileCategory; }
    public void setFileCategory(String fileCategory) { this.fileCategory = fileCategory; }
    public Integer getIsCover() { return isCover; }
    public void setIsCover(Integer isCover) { this.isCover = isCover; }
}
