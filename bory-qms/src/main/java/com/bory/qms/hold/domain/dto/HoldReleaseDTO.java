package com.bory.qms.hold.domain.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** 冻结释放 */
public class HoldReleaseDTO
{
    private Long holdId;

    @NotNull(message = "释放数量必须大于 0")
    @DecimalMin(value = "0", inclusive = false, message = "释放数量必须大于 0")
    private BigDecimal releaseQty;

    @NotBlank(message = "释放原因必填")
    private String reason;

    public Long getHoldId() { return holdId; }
    public void setHoldId(Long v) { this.holdId = v; }
    public BigDecimal getReleaseQty() { return releaseQty; }
    public void setReleaseQty(BigDecimal v) { this.releaseQty = v; }
    public String getReason() { return reason; }
    public void setReason(String v) { this.reason = v; }
}
