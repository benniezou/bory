package com.bory.inventory.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 库存台账对账审计记录：按（对账日期, 窗口类型）唯一，记录 RUNNING/SUCCESS/FAILED 与报告快照。
 *
 * @author bory
 */
public class ReconcileAudit
{
    private Long id;

    private LocalDate reconcileDate;

    private String windowType;

    private LocalDateTime windowStart;

    private LocalDateTime windowEnd;

    private String status;

    private String batchId;

    private Integer diffCount;

    private Boolean matched;

    private String reportJson;

    private String errorMessage;

    private LocalDateTime startedAt;

    private LocalDateTime finishedAt;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public LocalDate getReconcileDate()
    {
        return reconcileDate;
    }

    public void setReconcileDate(LocalDate reconcileDate)
    {
        this.reconcileDate = reconcileDate;
    }

    public String getWindowType()
    {
        return windowType;
    }

    public void setWindowType(String windowType)
    {
        this.windowType = windowType;
    }

    public LocalDateTime getWindowStart()
    {
        return windowStart;
    }

    public void setWindowStart(LocalDateTime windowStart)
    {
        this.windowStart = windowStart;
    }

    public LocalDateTime getWindowEnd()
    {
        return windowEnd;
    }

    public void setWindowEnd(LocalDateTime windowEnd)
    {
        this.windowEnd = windowEnd;
    }

    public String getStatus()
    {
        return status;
    }

    public void setStatus(String status)
    {
        this.status = status;
    }

    public String getBatchId()
    {
        return batchId;
    }

    public void setBatchId(String batchId)
    {
        this.batchId = batchId;
    }

    public Integer getDiffCount()
    {
        return diffCount;
    }

    public void setDiffCount(Integer diffCount)
    {
        this.diffCount = diffCount;
    }

    public Boolean getMatched()
    {
        return matched;
    }

    public void setMatched(Boolean matched)
    {
        this.matched = matched;
    }

    public String getReportJson()
    {
        return reportJson;
    }

    public void setReportJson(String reportJson)
    {
        this.reportJson = reportJson;
    }

    public String getErrorMessage()
    {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage)
    {
        this.errorMessage = errorMessage;
    }

    public LocalDateTime getStartedAt()
    {
        return startedAt;
    }

    public void setStartedAt(LocalDateTime startedAt)
    {
        this.startedAt = startedAt;
    }

    public LocalDateTime getFinishedAt()
    {
        return finishedAt;
    }

    public void setFinishedAt(LocalDateTime finishedAt)
    {
        this.finishedAt = finishedAt;
    }

    public LocalDateTime getCreateTime()
    {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime)
    {
        this.createTime = createTime;
    }

    public LocalDateTime getUpdateTime()
    {
        return updateTime;
    }

    public void setUpdateTime(LocalDateTime updateTime)
    {
        this.updateTime = updateTime;
    }
}
