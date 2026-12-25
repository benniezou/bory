package com.bory.eam.mold.domain.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * 启用/停用入参（design §6.4：档案页启停只改 enabled，不改 status）
 *
 * @author bory
 * @date 2026-12-05
 */
public class MoldEnableDTO
{
    /** 是否启用：1是/0否 */
    @NotNull(message = "启用状态不能为空")
    @Min(value = 0, message = "启用状态只能为0或1")
    @Max(value = 1, message = "启用状态只能为0或1")
    private Integer enabled;

    public Integer getEnabled() { return enabled; }
    public void setEnabled(Integer enabled) { this.enabled = enabled; }
}
