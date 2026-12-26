package com.bory.fms.asset.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 折旧批次冲销入参
 *
 * @author bory
 * @date 2026-12-04
 */
public class AssetDepreciationReverseDTO
{
    /** 冲销原因（必填，≤200 字） */
    @NotBlank(message = "冲销原因不能为空")
    @Size(max = 200, message = "冲销原因不能超过 200 字")
    private String reason;

    public String getReason()
    {
        return reason;
    }

    public void setReason(String reason)
    {
        this.reason = reason;
    }
}
