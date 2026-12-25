package com.bory.eam.mold.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 报废入参（design §5.5：非 IN_USE 且无 USING 才允许，写状态日志并置 enabled=0）
 *
 * @author bory
 * @date 2026-12-05
 */
public class MoldScrapDTO
{
    /** 报废原因（写状态日志 change_reason） */
    @NotBlank(message = "报废原因不能为空")
    @Size(max = 200, message = "报废原因长度不能超过200个字符")
    private String changeReason;

    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
}
