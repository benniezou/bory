package com.bory.pm.domain.dto;

import java.math.BigDecimal;

/**
 * 预算分配切片请求：阶段与月份二选一
 *
 * @author bory
 * @date 2026-12-08
 */
public class PmBudgetAllocationLineDTO
{
    /** 阶段切片；与 periodMonth 二选一 */
    private Long phaseId;
    /** 月份切片，格式 yyyy-MM；与 phaseId 二选一 */
    private String periodMonth;
    /** 分配金额，必须 >= 0 */
    private BigDecimal allocationAmount;
    private String allocationNote;

    public Long getPhaseId() { return phaseId; }
    public void setPhaseId(Long phaseId) { this.phaseId = phaseId; }
    public String getPeriodMonth() { return periodMonth; }
    public void setPeriodMonth(String periodMonth) { this.periodMonth = periodMonth; }
    public BigDecimal getAllocationAmount() { return allocationAmount; }
    public void setAllocationAmount(BigDecimal allocationAmount) { this.allocationAmount = allocationAmount; }
    public String getAllocationNote() { return allocationNote; }
    public void setAllocationNote(String allocationNote) { this.allocationNote = allocationNote; }
}
