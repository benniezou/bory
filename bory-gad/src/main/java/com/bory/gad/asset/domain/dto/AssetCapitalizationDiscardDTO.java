package com.bory.gad.asset.domain.dto;

import jakarta.validation.constraints.Size;

/**
 * 放弃转固入参
 *
 * @author bory
 * @date 2026-12-04
 */
public class AssetCapitalizationDiscardDTO
{
    /** 放弃原因（可空） */
    @Size(max = 500, message = "放弃原因长度不能超过500个字符")
    private String discardReason;

    public String getDiscardReason() { return discardReason; }
    public void setDiscardReason(String discardReason) { this.discardReason = discardReason; }
}
