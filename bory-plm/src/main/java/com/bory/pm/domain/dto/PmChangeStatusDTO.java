package com.bory.pm.domain.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 项目变更状态流转请求
 *
 * @author bory
 * @date 2026-12-08
 */
public class PmChangeStatusDTO
{
    /** 目标状态，必须在字典 erp_pm_change_status 内：DRAFT/SUBMITTED/APPROVED/REJECTED/CANCELLED */
    @NotBlank(message = "变更状态不能为空")
    private String approvalStatus;
    /** 审核意见 */
    private String reviewRemark;

    public String getApprovalStatus() { return approvalStatus; }
    public void setApprovalStatus(String approvalStatus) { this.approvalStatus = approvalStatus; }
    public String getReviewRemark() { return reviewRemark; }
    public void setReviewRemark(String reviewRemark) { this.reviewRemark = reviewRemark; }
}
