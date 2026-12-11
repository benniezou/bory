package com.bory.pm.domain.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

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
    @Pattern(regexp = "\\s*\\d{4}-\\d{2}\\s*", message = "月份格式必须为 yyyy-MM")
    private String periodMonth;
    /** 分配金额，必须 >= 0 */
    @NotNull(message = "分配金额不能为空且不能为负数")
    @DecimalMin(value = "0", message = "分配金额不能为空且不能为负数")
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
