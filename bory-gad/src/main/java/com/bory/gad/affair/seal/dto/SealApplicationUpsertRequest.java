package com.bory.gad.affair.seal.dto;

import java.time.LocalDateTime;
import java.util.List;

/** 用印申请新增/修改请求（V2.1：一申请一印章多文件明细；部门由申请人派生）。 */
public class SealApplicationUpsertRequest {

    private Long id;

    private Long sealId;

    private Long applicantEmployeeId;

    private LocalDateTime useTime;

    private String reason;

    private String remark;

    private List<SealApplicationDetailInput> details;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getSealId() { return sealId; }
    public void setSealId(Long sealId) { this.sealId = sealId; }
    public Long getApplicantEmployeeId() { return applicantEmployeeId; }
    public void setApplicantEmployeeId(Long applicantEmployeeId) { this.applicantEmployeeId = applicantEmployeeId; }
    public LocalDateTime getUseTime() { return useTime; }
    public void setUseTime(LocalDateTime useTime) { this.useTime = useTime; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public List<SealApplicationDetailInput> getDetails() { return details; }
    public void setDetails(List<SealApplicationDetailInput> details) { this.details = details; }
}
