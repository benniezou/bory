package com.bory.pm.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

import java.math.BigDecimal;

/**
 * 任务状态推进请求
 *
 * @author bory
 * @date 2026-12-08
 */
public class PmTaskActionDTO
{
    /** START/PROGRESS/BLOCK/RESUME/COMPLETE/REOPEN/CANCEL */
    @NotBlank(message = "任务动作不能为空")
    @Pattern(regexp = "START|PROGRESS|BLOCK|RESUME|COMPLETE|REOPEN|CANCEL", message = "不支持的任务动作")
    private String action;
    /** PROGRESS 时必填，0-99 */
    private BigDecimal progressPercent;
    /** BLOCK 时必填 */
    private String blockedReason;
    /** COMPLETE 时的完成说明 */
    private String completedRemark;
    /** 履历备注 */
    private String remark;

    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }
    public BigDecimal getProgressPercent() { return progressPercent; }
    public void setProgressPercent(BigDecimal progressPercent) { this.progressPercent = progressPercent; }
    public String getBlockedReason() { return blockedReason; }
    public void setBlockedReason(String blockedReason) { this.blockedReason = blockedReason; }
    public String getCompletedRemark() { return completedRemark; }
    public void setCompletedRemark(String completedRemark) { this.completedRemark = completedRemark; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
