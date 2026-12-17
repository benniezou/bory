package com.bory.gad.meeting.execution.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 会议服务执行记录完成请求（完成执行记录并联动申请完成）。 */
public class MeetingServiceExecutionCompleteRequest {

    private Long companyId;

    /** 完成时间；为空时默认当前时间 */
    private LocalDateTime completedAt;

    /** 执行结果（必填；也兼容 resultDescription 字段） */
    private String executionResult;

    /** 执行结果别名 */
    private String resultDescription;

    /** 实际费用（>= 0） */
    private BigDecimal actualCost;

    private String currencyCode;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }
    public String getExecutionResult() { return executionResult; }
    public void setExecutionResult(String executionResult) { this.executionResult = executionResult; }
    public String getResultDescription() { return resultDescription; }
    public void setResultDescription(String resultDescription) { this.resultDescription = resultDescription; }
    public BigDecimal getActualCost() { return actualCost; }
    public void setActualCost(BigDecimal actualCost) { this.actualCost = actualCost; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
}
