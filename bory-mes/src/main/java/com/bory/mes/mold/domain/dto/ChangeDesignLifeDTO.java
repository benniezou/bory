package com.bory.mes.mold.domain.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 设计寿命修改入参（design §5.4 调整的基线变更）：必须 > 0，原因必填；
 * 修改后重算 remaining_life/life_rate/warning_life/预警等级，但不改变模具状态
 * （不自动解锁，锁定态需走放行）。
 *
 * @author bory
 * @date 2026-12-05
 */
public class ChangeDesignLifeDTO
{
    /** 模具ID */
    @NotNull(message = "模具ID不能为空")
    private Long moldId;

    /** 新设计寿命（必须大于 0，life_rate 分母） */
    @NotNull(message = "设计寿命不能为空")
    @DecimalMin(value = "0.001", message = "设计寿命必须大于0")
    private BigDecimal designLife;

    /** 修改原因（必填） */
    @NotBlank(message = "修改原因不能为空")
    @Size(max = 500, message = "修改原因不能超过500个字符")
    private String reason;

    public Long getMoldId() { return moldId; }
    public void setMoldId(Long moldId) { this.moldId = moldId; }

    public BigDecimal getDesignLife() { return designLife; }
    public void setDesignLife(BigDecimal designLife) { this.designLife = designLife; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
