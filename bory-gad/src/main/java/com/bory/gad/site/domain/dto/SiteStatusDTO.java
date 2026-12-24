package com.bory.gad.site.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 地点启用/停用 DTO
 *
 * @author bory
 * @date 2026-11-30
 */
public class SiteStatusDTO
{
    /** 目标状态：ENABLED 启用 / DISABLED 停用 */
    @NotBlank(message = "目标状态不能为空")
    private String status;

    /** 变更原因（写入审计日志） */
    @Size(max = 255, message = "变更原因长度不能超过255个字符")
    private String reason;

    public String getStatus()
    {
        return status;
    }

    public void setStatus(String status)
    {
        this.status = status;
    }

    public String getReason()
    {
        return reason;
    }

    public void setReason(String reason)
    {
        this.reason = reason;
    }
}
