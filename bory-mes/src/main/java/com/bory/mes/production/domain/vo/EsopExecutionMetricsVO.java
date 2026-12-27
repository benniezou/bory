package com.bory.mes.production.domain.vo;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * FE-08 现场执行四率同屏（GET /mes/esop/dashboard/execution/metrics，§四）。
 * <p>
 * R_s=已完成必需步骤/应完成必需步骤（分母取执行时快照，BI05）；R_e=发生异常执行/有效执行；
 * R_c=发生异常的安全关键步骤/实际执行的安全关键步骤；R_m=应执行未执行的安全关键步骤/应执行安全关键步骤。
 * <b>R_c 与 R_m 必须同屏呈现（J03/FE-T 硬要求），mustShowTogether 恒为 true 供前端校验</b>。
 * team 维度：班组主数据无权威表（FE-G74），一期返回 UNSUPPORTED 不臆算。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
public class EsopExecutionMetricsVO implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 本次分组维度（product/operation/equipment/mold/team/sopVersion） */
    private String dimension;
    /** 维度是否支持（team=false） */
    private Boolean dimensionSupported;
    /** UNSUPPORTED 原因（FE-G74 等） */
    private String dimensionUnsupportedReason;
    /** R_c 与 R_m 同屏硬约束标记（恒 true，前端缺一即报错） */
    private Boolean mustShowTogether = Boolean.TRUE;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime asOfTime;
    /** BI01 时间轴=执行 start_time */
    private String statAxisNote;
    /** BI03/BI04/BI05 口径 */
    private String caliberNote;
    /** 安全关键判定依赖 SOP 只读端口；端口缺席时 rc/rm 为 null 并在此说明 */
    private List<String> notes = new ArrayList<>();

    private List<MetricRow> rows = new ArrayList<>();

    /** 单维度值四率行 */
    public static class MetricRow implements Serializable
    {
        private static final long serialVersionUID = 1L;

        /** 维度值（product/mold/sopVersion 为 Long 字符串化；operation 为 seq；equipment 为编码） */
        private String dimValue;
        private Long executionCount;
        private Long completedCount;
        private Long exceptionExecutionCount;
        private Long requiredStepTotal;
        private Long requiredStepDone;
        /** R_s（%） */
        private BigDecimal requiredStepCompletionRate;
        /** R_e（%） */
        private BigDecimal exceptionRate;
        /** 实际执行的安全关键步骤数（R_c 分母） */
        private Long safetyExecutedSteps;
        /** 发生异常的安全关键步骤数（R_c 分子） */
        private Long safetyAbnormalSteps;
        /** R_c（%） */
        private BigDecimal safetyCriticalAbnormalRate;
        /** 应执行的安全关键步骤数（R_m 分母） */
        private Long safetyPlannedSteps;
        /** 应执行未执行的安全关键步骤数（R_m 分子） */
        private Long safetyNotExecutedSteps;
        /** R_m（%） */
        private BigDecimal safetyCriticalMissRate;
        /** 该行安全关键步骤是否可判定（端口缺席/版本悬空=false，rc/rm=null） */
        private Boolean safetyJudgable;

        public String getDimValue() { return dimValue; }
        public void setDimValue(String dimValue) { this.dimValue = dimValue; }
        public Long getExecutionCount() { return executionCount; }
        public void setExecutionCount(Long executionCount) { this.executionCount = executionCount; }
        public Long getCompletedCount() { return completedCount; }
        public void setCompletedCount(Long completedCount) { this.completedCount = completedCount; }
        public Long getExceptionExecutionCount() { return exceptionExecutionCount; }
        public void setExceptionExecutionCount(Long exceptionExecutionCount) { this.exceptionExecutionCount = exceptionExecutionCount; }
        public Long getRequiredStepTotal() { return requiredStepTotal; }
        public void setRequiredStepTotal(Long requiredStepTotal) { this.requiredStepTotal = requiredStepTotal; }
        public Long getRequiredStepDone() { return requiredStepDone; }
        public void setRequiredStepDone(Long requiredStepDone) { this.requiredStepDone = requiredStepDone; }
        public BigDecimal getRequiredStepCompletionRate() { return requiredStepCompletionRate; }
        public void setRequiredStepCompletionRate(BigDecimal requiredStepCompletionRate) { this.requiredStepCompletionRate = requiredStepCompletionRate; }
        public BigDecimal getExceptionRate() { return exceptionRate; }
        public void setExceptionRate(BigDecimal exceptionRate) { this.exceptionRate = exceptionRate; }
        public Long getSafetyExecutedSteps() { return safetyExecutedSteps; }
        public void setSafetyExecutedSteps(Long safetyExecutedSteps) { this.safetyExecutedSteps = safetyExecutedSteps; }
        public Long getSafetyAbnormalSteps() { return safetyAbnormalSteps; }
        public void setSafetyAbnormalSteps(Long safetyAbnormalSteps) { this.safetyAbnormalSteps = safetyAbnormalSteps; }
        public BigDecimal getSafetyCriticalAbnormalRate() { return safetyCriticalAbnormalRate; }
        public void setSafetyCriticalAbnormalRate(BigDecimal safetyCriticalAbnormalRate) { this.safetyCriticalAbnormalRate = safetyCriticalAbnormalRate; }
        public Long getSafetyPlannedSteps() { return safetyPlannedSteps; }
        public void setSafetyPlannedSteps(Long safetyPlannedSteps) { this.safetyPlannedSteps = safetyPlannedSteps; }
        public Long getSafetyNotExecutedSteps() { return safetyNotExecutedSteps; }
        public void setSafetyNotExecutedSteps(Long safetyNotExecutedSteps) { this.safetyNotExecutedSteps = safetyNotExecutedSteps; }
        public BigDecimal getSafetyCriticalMissRate() { return safetyCriticalMissRate; }
        public void setSafetyCriticalMissRate(BigDecimal safetyCriticalMissRate) { this.safetyCriticalMissRate = safetyCriticalMissRate; }
        public Boolean getSafetyJudgable() { return safetyJudgable; }
        public void setSafetyJudgable(Boolean safetyJudgable) { this.safetyJudgable = safetyJudgable; }
    }

    public String getDimension() { return dimension; }
    public void setDimension(String dimension) { this.dimension = dimension; }

    public Boolean getDimensionSupported() { return dimensionSupported; }
    public void setDimensionSupported(Boolean dimensionSupported) { this.dimensionSupported = dimensionSupported; }

    public String getDimensionUnsupportedReason() { return dimensionUnsupportedReason; }
    public void setDimensionUnsupportedReason(String dimensionUnsupportedReason) { this.dimensionUnsupportedReason = dimensionUnsupportedReason; }

    public Boolean getMustShowTogether() { return mustShowTogether; }
    public void setMustShowTogether(Boolean mustShowTogether) { this.mustShowTogether = mustShowTogether; }

    public LocalDateTime getAsOfTime() { return asOfTime; }
    public void setAsOfTime(LocalDateTime asOfTime) { this.asOfTime = asOfTime; }

    public String getStatAxisNote() { return statAxisNote; }
    public void setStatAxisNote(String statAxisNote) { this.statAxisNote = statAxisNote; }

    public String getCaliberNote() { return caliberNote; }
    public void setCaliberNote(String caliberNote) { this.caliberNote = caliberNote; }

    public List<String> getNotes() { return notes; }
    public void setNotes(List<String> notes) { this.notes = notes; }

    public List<MetricRow> getRows() { return rows; }
    public void setRows(List<MetricRow> rows) { this.rows = rows; }
}
