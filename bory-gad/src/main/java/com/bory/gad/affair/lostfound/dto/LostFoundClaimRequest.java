package com.bory.gad.affair.lostfound.dto;

/** 失物认领申请提交请求。 */
public class LostFoundClaimRequest {

    private Long companyId;

    private Long lostFoundId;

    private Long claimantEmployeeId;

    private String claimantName;

    private Long claimantDepartmentId;

    private String claimDescription;

    private String remark;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getLostFoundId() { return lostFoundId; }
    public void setLostFoundId(Long lostFoundId) { this.lostFoundId = lostFoundId; }
    public Long getClaimantEmployeeId() { return claimantEmployeeId; }
    public void setClaimantEmployeeId(Long claimantEmployeeId) { this.claimantEmployeeId = claimantEmployeeId; }
    public String getClaimantName() { return claimantName; }
    public void setClaimantName(String claimantName) { this.claimantName = claimantName; }
    public Long getClaimantDepartmentId() { return claimantDepartmentId; }
    public void setClaimantDepartmentId(Long claimantDepartmentId) { this.claimantDepartmentId = claimantDepartmentId; }
    public String getClaimDescription() { return claimDescription; }
    public void setClaimDescription(String claimDescription) { this.claimDescription = claimDescription; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
