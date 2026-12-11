package com.bory.pm.domain.dto;

import jakarta.validation.constraints.NotBlank;

import java.time.LocalDate;

/**
 * 项目里程碑状态流转请求
 *
 * @author bory
 * @date 2026-12-08
 */
public class PmMilestoneStatusDTO
{
    /** 目标状态，必须在字典 erp_pm_milestone_status 内：PENDING/ACHIEVED/MISSED/CANCELLED */
    @NotBlank(message = "里程碑状态不能为空")
    private String status;
    /** 达成时可选的实际完成日期，不传取当天 */
    private LocalDate actualDate;
    private String remark;

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDate getActualDate() { return actualDate; }
    public void setActualDate(LocalDate actualDate) { this.actualDate = actualDate; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
