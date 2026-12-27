package com.bory.mes.production.domain.vo;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import com.bory.mes.production.domain.MesEsopExecution;
import com.bory.mes.production.domain.MesEsopExecutionStep;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * ESOP 执行进度视图（§8/§11 V09：完成率=已完必需步骤/必需步骤，分母取冻结快照；
 * 完成率轴与结果轴两轴不合并；安全关键未完成 → canFinish=false 正交硬规则，不受完成率影响）。
 *
 * @author bory
 * @date 2026-12-28
 */
public class EsopExecutionProgressVO implements Serializable
{
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long executionId;
    private String execStatus;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sopId;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sopVersionId;
    /** 完成率（0-100，分母=快照冻结的必需步骤数） */
    private BigDecimal completionRate;
    private Integer requiredStepTotal;
    private Integer requiredStepDone;
    private Integer stepTotal;
    private Integer stepDone;
    /** 未完成的必需安全关键步骤数（>0 时不得判完成，正交硬规则） */
    private Integer safetyPendingCount;
    /** 待补证据的必需证据步骤数 */
    private Integer evidencePendingCount;
    /** 是否可判完成：全部必需步骤完成 且 安全关键无未完成 */
    private Boolean canFinish;
    private String blockedReason;
    private MesEsopExecution execution;
    private List<MesEsopExecutionStep> steps = new ArrayList<>();

    public Long getExecutionId() { return executionId; }
    public void setExecutionId(Long executionId) { this.executionId = executionId; }
    public String getExecStatus() { return execStatus; }
    public void setExecStatus(String execStatus) { this.execStatus = execStatus; }
    public Long getSopId() { return sopId; }
    public void setSopId(Long sopId) { this.sopId = sopId; }
    public Long getSopVersionId() { return sopVersionId; }
    public void setSopVersionId(Long sopVersionId) { this.sopVersionId = sopVersionId; }
    public BigDecimal getCompletionRate() { return completionRate; }
    public void setCompletionRate(BigDecimal completionRate) { this.completionRate = completionRate; }
    public Integer getRequiredStepTotal() { return requiredStepTotal; }
    public void setRequiredStepTotal(Integer requiredStepTotal) { this.requiredStepTotal = requiredStepTotal; }
    public Integer getRequiredStepDone() { return requiredStepDone; }
    public void setRequiredStepDone(Integer requiredStepDone) { this.requiredStepDone = requiredStepDone; }
    public Integer getStepTotal() { return stepTotal; }
    public void setStepTotal(Integer stepTotal) { this.stepTotal = stepTotal; }
    public Integer getStepDone() { return stepDone; }
    public void setStepDone(Integer stepDone) { this.stepDone = stepDone; }
    public Integer getSafetyPendingCount() { return safetyPendingCount; }
    public void setSafetyPendingCount(Integer safetyPendingCount) { this.safetyPendingCount = safetyPendingCount; }
    public Integer getEvidencePendingCount() { return evidencePendingCount; }
    public void setEvidencePendingCount(Integer evidencePendingCount) { this.evidencePendingCount = evidencePendingCount; }
    public Boolean getCanFinish() { return canFinish; }
    public void setCanFinish(Boolean canFinish) { this.canFinish = canFinish; }
    public String getBlockedReason() { return blockedReason; }
    public void setBlockedReason(String blockedReason) { this.blockedReason = blockedReason; }
    public MesEsopExecution getExecution() { return execution; }
    public void setExecution(MesEsopExecution execution) { this.execution = execution; }
    public List<MesEsopExecutionStep> getSteps() { return steps; }
    public void setSteps(List<MesEsopExecutionStep> steps) { this.steps = steps; }
}
