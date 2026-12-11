package com.bory.pm.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * 项目状态流转请求
 *
 * @author bory
 * @date 2026-12-08
 */
public class PmProjectStatusDTO
{
    /** SUBMIT/PAUSE/RESUME/CANCEL */
    @NotBlank(message = "状态动作不能为空")
    @Pattern(regexp = "SUBMIT|PAUSE|RESUME|CANCEL", message = "不支持的状态动作")
    private String action;
    /** 暂停、取消时必填 */
    private String reason;

    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
