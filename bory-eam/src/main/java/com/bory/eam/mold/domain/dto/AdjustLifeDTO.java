package com.bory.eam.mold.domain.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 寿命人工调整入参（design §5.4）：change_qty 可正可负，调整后 current_life 不得为负；
 * 原因必填（受保护操作留痕）；不自动解锁，锁定态需走放行。
 *
 * @author bory
 * @date 2026-12-05
 */
public class AdjustLifeDTO
{
    /** 模具ID */
    @NotNull(message = "模具ID不能为空")
    private Long moldId;

    /** 调整数量（正=增加累计寿命，负=修正高估），不能为 0 */
    @NotNull(message = "调整数量不能为空")
    private BigDecimal changeQty;

    /** 调整原因（必填） */
    @NotBlank(message = "调整原因不能为空")
    @Size(max = 500, message = "调整原因不能超过500个字符")
    private String reason;

    public Long getMoldId() { return moldId; }
    public void setMoldId(Long moldId) { this.moldId = moldId; }

    public BigDecimal getChangeQty() { return changeQty; }
    public void setChangeQty(BigDecimal changeQty) { this.changeQty = changeQty; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
