package com.bory.mes.production.domain.dto;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * ESOP 步骤提交载荷（§3.2.6：每次提交追加明细，主行只保留最终裁决；K01/D24）。
 *
 * @author bory
 * @date 2026-12-28
 */
public class EsopStepSubmitDTO implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** mes_esop_execution_step.id */
    private Long executionStepId;
    /** 动作：START（进入 IN_PROGRESS）/SUBMIT（最终裁决）/SKIP（仅非安全关键，须理由） */
    private String action;
    /** 实测值（有参数界限时必填，服务端按闭区间 L≤x≤U 终判，左闭右开仅用于生效区间） */
    private String measuredValue;
    /** 本次提交结果（PASS/PARTIAL/FAIL/SKIPPED；WARN_ACK 由服务端按警告确认推导） */
    private String resultStatus;
    /** SKIP 理由（安全关键步骤禁用 SKIP，硬规则） */
    private String skipReason;
    /** 警告确认（confirm_required 步骤须 true；警告确认放行时结果轴记 WARN_ACK） */
    private Boolean confirmFlag;
    /** 警告确认理由（WARN_ACK 时必填） */
    private String warnAckReason;
    /** 随提交关联的证据 id（可空，可后补） */
    private Long evidenceId;
    /** 阅读时长秒（must_read 步骤累计，可空） */
    private Integer readingSeconds;

    public Long getExecutionStepId() { return executionStepId; }
    public void setExecutionStepId(Long executionStepId) { this.executionStepId = executionStepId; }
    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }
    public String getMeasuredValue() { return measuredValue; }
    public void setMeasuredValue(String measuredValue) { this.measuredValue = measuredValue; }
    public String getResultStatus() { return resultStatus; }
    public void setResultStatus(String resultStatus) { this.resultStatus = resultStatus; }
    public String getSkipReason() { return skipReason; }
    public void setSkipReason(String skipReason) { this.skipReason = skipReason; }
    public Boolean getConfirmFlag() { return confirmFlag; }
    public void setConfirmFlag(Boolean confirmFlag) { this.confirmFlag = confirmFlag; }
    public String getWarnAckReason() { return warnAckReason; }
    public void setWarnAckReason(String warnAckReason) { this.warnAckReason = warnAckReason; }
    public Long getEvidenceId() { return evidenceId; }
    public void setEvidenceId(Long evidenceId) { this.evidenceId = evidenceId; }
    public Integer getReadingSeconds() { return readingSeconds; }
    public void setReadingSeconds(Integer readingSeconds) { this.readingSeconds = readingSeconds; }

    /** 提交时刻（缺省服务端当前时间） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime submittedAt;
    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime submittedAt) { this.submittedAt = submittedAt; }

    public BigDecimal measuredAsDecimal()
    {
        if (measuredValue == null || measuredValue.isBlank())
        {
            return null;
        }
        try
        {
            return new BigDecimal(measuredValue.trim());
        }
        catch (NumberFormatException e)
        {
            return null;
        }
    }
}
