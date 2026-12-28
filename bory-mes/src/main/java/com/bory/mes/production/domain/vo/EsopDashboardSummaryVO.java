package com.bory.mes.production.domain.vo;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * FE-08 综合看板核心指标卡（GET /mes/esop/dashboard/summary）。
 * <p>
 * 口径要点（设计文档 §三/§八）：
 * <ul>
 *   <li>BI01：统计时间轴=执行发生时间（mes_esop_execution.start_time），statAxisNote 明示；</li>
 *   <li>BI03：match_mode='TEST' 的模拟匹配挂接执行不入任何指标（补录行 match_item_id 为空视为正式）；</li>
 *   <li>BI04：completionRate 分子仅 COMPLETED，ABORTED 计入分母不计入分子；分母「可统计执行」=
 *       时间窗内全部正式执行（含 IN_PROGRESS/SUSPENDED/ABORTED，BI02 不排除异常抬高完成率）；</li>
 *   <li>BI05：requiredStepCompletionRate（R_s）分母取执行时快照 required_flag=1 的步骤，非当前 SOP 版本；</li>
 *   <li>J01/FE-G69：无已批准应覆盖清单，不出正式覆盖率——仅返回 configuredScenarioCoverage
 *       （已配规则场景内的 COVERED 口径，J06 只看版本状态与生效区间）+ coverageCaliber 声明。</li>
 * </ul>
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
public class EsopDashboardSummaryVO implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 取数时刻（unclosedIssueCount 等时点指标的 as-of） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime asOfTime;
    /** BI01 时间轴口径 */
    private String statAxisNote;
    /** BI02/BI04 分母与 ABORTED 口径 */
    private String caliberNote;

    /** 正式 ESOP 执行记录数（排除 TEST 模拟，BI03） */
    private Long executionCount;
    private Long completedExecutionCount;
    private Long abortedExecutionCount;
    private Long inProgressExecutionCount;
    private Long suspendedExecutionCount;
    /** 已完成/可统计执行（ABORTED 不算完成，BI04） */
    private BigDecimal completionRate;
    /** 发生异常的执行记录数（步骤 FAIL/参数 FAIL/挂异常单） */
    private Long exceptionExecutionCount;
    /** 发生异常的执行/可统计执行（不是产品不良率） */
    private BigDecimal exceptionRate;

    private Long requiredStepTotal;
    private Long requiredStepDone;
    /** R_s：分母=执行时快照必需步骤（BI05/V09） */
    private BigDecimal requiredStepCompletionRate;

    /** 未关闭异常数（时点指标，配 asOfTime） */
    private Long unclosedIssueCount;

    /** 已配规则场景覆盖（COVERED 场景/已配规则场景；非正式覆盖率，J01/FE-G69） */
    private BigDecimal configuredScenarioCoverage;
    private Long coveredScenarioCount;
    private Long configuredScenarioCount;
    /** 固定 CONFIGURED_SCENARIOS_ONLY：一期仅已配规则场景可算 */
    private String coverageCaliber;
    /** 口径局限声明（无批准应覆盖清单，分母不含未配规则场景） */
    private String coverageLimitationNote;

    /** 传入但一期无载体的筛选项说明 */
    private List<String> unsupportedFilterNotes = new ArrayList<>();
    /** 其他口径备注（SOP 端口缺席导致 R_c/R_m/版本判定降级等） */
    private List<String> notes = new ArrayList<>();

    public LocalDateTime getAsOfTime() { return asOfTime; }
    public void setAsOfTime(LocalDateTime asOfTime) { this.asOfTime = asOfTime; }

    public String getStatAxisNote() { return statAxisNote; }
    public void setStatAxisNote(String statAxisNote) { this.statAxisNote = statAxisNote; }

    public String getCaliberNote() { return caliberNote; }
    public void setCaliberNote(String caliberNote) { this.caliberNote = caliberNote; }

    public Long getExecutionCount() { return executionCount; }
    public void setExecutionCount(Long executionCount) { this.executionCount = executionCount; }

    public Long getCompletedExecutionCount() { return completedExecutionCount; }
    public void setCompletedExecutionCount(Long completedExecutionCount) { this.completedExecutionCount = completedExecutionCount; }

    public Long getAbortedExecutionCount() { return abortedExecutionCount; }
    public void setAbortedExecutionCount(Long abortedExecutionCount) { this.abortedExecutionCount = abortedExecutionCount; }

    public Long getInProgressExecutionCount() { return inProgressExecutionCount; }
    public void setInProgressExecutionCount(Long inProgressExecutionCount) { this.inProgressExecutionCount = inProgressExecutionCount; }

    public Long getSuspendedExecutionCount() { return suspendedExecutionCount; }
    public void setSuspendedExecutionCount(Long suspendedExecutionCount) { this.suspendedExecutionCount = suspendedExecutionCount; }

    public BigDecimal getCompletionRate() { return completionRate; }
    public void setCompletionRate(BigDecimal completionRate) { this.completionRate = completionRate; }

    public Long getExceptionExecutionCount() { return exceptionExecutionCount; }
    public void setExceptionExecutionCount(Long exceptionExecutionCount) { this.exceptionExecutionCount = exceptionExecutionCount; }

    public BigDecimal getExceptionRate() { return exceptionRate; }
    public void setExceptionRate(BigDecimal exceptionRate) { this.exceptionRate = exceptionRate; }

    public Long getRequiredStepTotal() { return requiredStepTotal; }
    public void setRequiredStepTotal(Long requiredStepTotal) { this.requiredStepTotal = requiredStepTotal; }

    public Long getRequiredStepDone() { return requiredStepDone; }
    public void setRequiredStepDone(Long requiredStepDone) { this.requiredStepDone = requiredStepDone; }

    public BigDecimal getRequiredStepCompletionRate() { return requiredStepCompletionRate; }
    public void setRequiredStepCompletionRate(BigDecimal requiredStepCompletionRate) { this.requiredStepCompletionRate = requiredStepCompletionRate; }

    public Long getUnclosedIssueCount() { return unclosedIssueCount; }
    public void setUnclosedIssueCount(Long unclosedIssueCount) { this.unclosedIssueCount = unclosedIssueCount; }

    public BigDecimal getConfiguredScenarioCoverage() { return configuredScenarioCoverage; }
    public void setConfiguredScenarioCoverage(BigDecimal configuredScenarioCoverage) { this.configuredScenarioCoverage = configuredScenarioCoverage; }

    public Long getCoveredScenarioCount() { return coveredScenarioCount; }
    public void setCoveredScenarioCount(Long coveredScenarioCount) { this.coveredScenarioCount = coveredScenarioCount; }

    public Long getConfiguredScenarioCount() { return configuredScenarioCount; }
    public void setConfiguredScenarioCount(Long configuredScenarioCount) { this.configuredScenarioCount = configuredScenarioCount; }

    public String getCoverageCaliber() { return coverageCaliber; }
    public void setCoverageCaliber(String coverageCaliber) { this.coverageCaliber = coverageCaliber; }

    public String getCoverageLimitationNote() { return coverageLimitationNote; }
    public void setCoverageLimitationNote(String coverageLimitationNote) { this.coverageLimitationNote = coverageLimitationNote; }

    public List<String> getUnsupportedFilterNotes() { return unsupportedFilterNotes; }
    public void setUnsupportedFilterNotes(List<String> unsupportedFilterNotes) { this.unsupportedFilterNotes = unsupportedFilterNotes; }

    public List<String> getNotes() { return notes; }
    public void setNotes(List<String> notes) { this.notes = notes; }
}
