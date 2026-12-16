package com.bory.qms.inspection.domain.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;

/** 提交检验 */
public class OrderSubmitDTO
{
    @DecimalMin(value = "0", inclusive = false, message = "实际检验数量必须大于 0")
    private BigDecimal inspectedQty;
    private BigDecimal passQty;
    private BigDecimal failQty;
    private String conclusion;

    public BigDecimal getInspectedQty() { return inspectedQty; }
    public void setInspectedQty(BigDecimal v) { this.inspectedQty = v; }
    public BigDecimal getPassQty() { return passQty; }
    public void setPassQty(BigDecimal v) { this.passQty = v; }
    public BigDecimal getFailQty() { return failQty; }
    public void setFailQty(BigDecimal v) { this.failQty = v; }
    public String getConclusion() { return conclusion; }
    public void setConclusion(String v) { this.conclusion = v; }
}
