package com.bory.fms.asset.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * 折旧试算入参
 *
 * @author bory
 * @date 2026-12-04
 */
public class AssetDepreciationPreviewDTO
{
    /** 计提期间（YYYY-MM） */
    @NotBlank(message = "计提期间不能为空")
    @Pattern(regexp = "^\\d{4}-(0[1-9]|1[0-2])$", message = "计提期间格式必须为 YYYY-MM")
    private String periodMonth;

    public String getPeriodMonth() { return periodMonth; }
    public void setPeriodMonth(String periodMonth) { this.periodMonth = periodMonth; }
}
