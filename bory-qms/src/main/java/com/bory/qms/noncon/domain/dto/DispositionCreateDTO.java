package com.bory.qms.noncon.domain.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** 处置决定申请 */
public class DispositionCreateDTO
{
    private Long ncrId;

    @NotBlank(message = "处置方式非法")
    @Pattern(regexp = "RETURN|REWORK|REPAIR|SCRAP|USE_AS_IS|SORTING", message = "处置方式非法")
    private String dispositionType;

    @NotNull(message = "处置数量必须大于 0")
    @DecimalMin(value = "0", inclusive = false, message = "处置数量必须大于 0")
    private BigDecimal dispositionQty;

    private String decisionReason;

    public Long getNcrId() { return ncrId; }
    public void setNcrId(Long v) { this.ncrId = v; }
    public String getDispositionType() { return dispositionType; }
    public void setDispositionType(String v) { this.dispositionType = v; }
    public BigDecimal getDispositionQty() { return dispositionQty; }
    public void setDispositionQty(BigDecimal v) { this.dispositionQty = v; }
    public String getDecisionReason() { return decisionReason; }
    public void setDecisionReason(String v) { this.decisionReason = v; }
}
