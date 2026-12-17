package com.bory.gad.affair.seal.dto;

import java.time.LocalDateTime;

/** 用印申请新增/修改请求。 */
public class SealApplicationUpsertRequest {

    private Long id;

    private Long companyId;

    private Long sealId;

    private Long departmentId;

    private String documentTitle;

    /** CONTRACT/AGREEMENT/LETTER/CERTIFICATE/OTHER */
    private String documentType;

    private Integer documentCount;

    private Integer sealCount;

    private String usagePurpose;

    private String externalParty;

    private LocalDateTime expectedUseAt;

    private String remark;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getSealId() { return sealId; }
    public void setSealId(Long sealId) { this.sealId = sealId; }
    public Long getDepartmentId() { return departmentId; }
    public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }
    public String getDocumentTitle() { return documentTitle; }
    public void setDocumentTitle(String documentTitle) { this.documentTitle = documentTitle; }
    public String getDocumentType() { return documentType; }
    public void setDocumentType(String documentType) { this.documentType = documentType; }
    public Integer getDocumentCount() { return documentCount; }
    public void setDocumentCount(Integer documentCount) { this.documentCount = documentCount; }
    public Integer getSealCount() { return sealCount; }
    public void setSealCount(Integer sealCount) { this.sealCount = sealCount; }
    public String getUsagePurpose() { return usagePurpose; }
    public void setUsagePurpose(String usagePurpose) { this.usagePurpose = usagePurpose; }
    public String getExternalParty() { return externalParty; }
    public void setExternalParty(String externalParty) { this.externalParty = externalParty; }
    public LocalDateTime getExpectedUseAt() { return expectedUseAt; }
    public void setExpectedUseAt(LocalDateTime expectedUseAt) { this.expectedUseAt = expectedUseAt; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
