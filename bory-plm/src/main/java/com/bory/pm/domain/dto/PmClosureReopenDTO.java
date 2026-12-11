package com.bory.pm.domain.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 项目重开请求
 *
 * @author bory
 * @date 2026-12-08
 */
public class PmClosureReopenDTO
{
    /** 重开原因，必填 */
    @NotBlank(message = "重开原因不能为空")
    private String reason;

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
