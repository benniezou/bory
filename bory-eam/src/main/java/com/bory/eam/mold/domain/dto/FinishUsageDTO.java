package com.bory.eam.mold.domain.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 下模结算入参（design §5.2）
 * <p>
 * 只做基础形状约束：读数/产量口径、基线差、修正原因是否必填、寿命锁定
 * 全部由 IMoldUsageService.finishUsage 在事务内判定。
 * COUNTER 计量必须给 endCounter；OUTPUT_QTY 计量的 outputQty 为空表示
 * 采用系统自动值（基线差）。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
public class FinishUsageDTO
{
    /** 使用记录ID */
    @NotNull(message = "使用记录不能为空")
    private Long usageId;

    /** 结束计数器读数（COUNTER 必填） */
    @DecimalMin(value = "0", message = "结束计数器读数不能为负")
    private BigDecimal endCounter;

    /** 车间确认产量（OUTPUT_QTY；为空取系统自动值） */
    @DecimalMin(value = "0", message = "车间确认产量不能为负")
    private BigDecimal outputQty;

    /** 确认值≠自动值时必填的修正原因 */
    @Size(max = 500, message = "修正原因长度不能超过500")
    private String adjustReason;

    public Long getUsageId() { return usageId; }
    public void setUsageId(Long usageId) { this.usageId = usageId; }

    public BigDecimal getEndCounter() { return endCounter; }
    public void setEndCounter(BigDecimal endCounter) { this.endCounter = endCounter; }

    public BigDecimal getOutputQty() { return outputQty; }
    public void setOutputQty(BigDecimal outputQty) { this.outputQty = outputQty; }

    public String getAdjustReason() { return adjustReason; }
    public void setAdjustReason(String adjustReason) { this.adjustReason = adjustReason; }
}
