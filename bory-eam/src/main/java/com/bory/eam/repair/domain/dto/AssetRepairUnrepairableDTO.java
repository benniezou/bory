package com.bory.eam.repair.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 维修工单标记无法修复入参
 *
 * @author bory
 * @date 2026-12-02
 */
public class AssetRepairUnrepairableDTO
{
    /** 无法修复原因 */
    @NotBlank(message = "无法修复原因不能为空")
    @Size(max = 500, message = "无法修复原因长度不能超过500个字符")
    private String reason;

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
