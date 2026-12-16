package com.bory.qms.noncon.domain.dto;

import jakarta.validation.constraints.NotNull;

/** 处置决定审批 */
public class DispositionApproveDTO
{
    @NotNull(message = "审批参数不完整")
    private Long dispositionId;

    @NotNull(message = "审批参数不完整")
    private Boolean approved;

    private String remark;

    public Long getDispositionId() { return dispositionId; }
    public void setDispositionId(Long v) { this.dispositionId = v; }
    public Boolean getApproved() { return approved; }
    public void setApproved(Boolean v) { this.approved = v; }
    public String getRemark() { return remark; }
    public void setRemark(String v) { this.remark = v; }
}
