package com.bory.mes.mold.domain.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 超寿命放行入参（design §5.4）：qty 必须 > 0，累加 life_release_qty；
 * 当累计额度足以覆盖超寿命量且状态为 LOCKED 时恢复 AVAILABLE。
 *
 * @author bory
 * @date 2026-12-05
 */
public class ReleaseLifeDTO
{
    /** 本次放行数量（>0，累加到 life_release_qty） */
    @NotNull(message = "放行数量不能为空")
    @DecimalMin(value = "0.001", message = "放行数量必须大于0")
    private BigDecimal qty;

    /** 放行原因（必填，与审批人一并写入状态日志） */
    @NotBlank(message = "放行原因不能为空")
    @Size(max = 500, message = "放行原因不能超过500个字符")
    private String reason;

    public BigDecimal getQty() { return qty; }
    public void setQty(BigDecimal qty) { this.qty = qty; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
