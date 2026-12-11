package com.bory.pm.domain.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 项目问题状态流转请求
 *
 * @author bory
 * @date 2026-12-08
 */
public class PmIssueStatusDTO
{
    /** 目标状态，必须在字典 erp_pm_issue_status 内：OPEN/IN_PROGRESS/RESOLVED/CLOSED/CANCELLED */
    @NotBlank(message = "问题状态不能为空")
    private String status;
    private String remark;

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
