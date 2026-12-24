package com.bory.fms.workbench.domain.dto;

import java.math.BigDecimal;

public class DashboardSummary
{
    private Long periodId;

    private String periodName;

    private String periodStatus;

    private String closeStatus;

    private int draftCount;

    private int reviewedCount;

    private int postedCount;

    private int reversedCount;

    private BigDecimal periodDebit;

    private BigDecimal periodCredit;

    private int subjectCount;

    private int enabledSubjectCount;

    public Long getPeriodId()
    {
        return periodId;
    }

    public void setPeriodId(Long periodId)
    {
        this.periodId = periodId;
    }

    public String getPeriodName()
    {
        return periodName;
    }

    public void setPeriodName(String periodName)
    {
        this.periodName = periodName;
    }

    public String getPeriodStatus()
    {
        return periodStatus;
    }

    public void setPeriodStatus(String periodStatus)
    {
        this.periodStatus = periodStatus;
    }

    public String getCloseStatus()
    {
        return closeStatus;
    }

    public void setCloseStatus(String closeStatus)
    {
        this.closeStatus = closeStatus;
    }

    public int getDraftCount()
    {
        return draftCount;
    }

    public void setDraftCount(int draftCount)
    {
        this.draftCount = draftCount;
    }

    public int getReviewedCount()
    {
        return reviewedCount;
    }

    public void setReviewedCount(int reviewedCount)
    {
        this.reviewedCount = reviewedCount;
    }

    public int getPostedCount()
    {
        return postedCount;
    }

    public void setPostedCount(int postedCount)
    {
        this.postedCount = postedCount;
    }

    public int getReversedCount()
    {
        return reversedCount;
    }

    public void setReversedCount(int reversedCount)
    {
        this.reversedCount = reversedCount;
    }

    public BigDecimal getPeriodDebit()
    {
        return periodDebit;
    }

    public void setPeriodDebit(BigDecimal periodDebit)
    {
        this.periodDebit = periodDebit;
    }

    public BigDecimal getPeriodCredit()
    {
        return periodCredit;
    }

    public void setPeriodCredit(BigDecimal periodCredit)
    {
        this.periodCredit = periodCredit;
    }

    public int getSubjectCount()
    {
        return subjectCount;
    }

    public void setSubjectCount(int subjectCount)
    {
        this.subjectCount = subjectCount;
    }

    public int getEnabledSubjectCount()
    {
        return enabledSubjectCount;
    }

    public void setEnabledSubjectCount(int enabledSubjectCount)
    {
        this.enabledSubjectCount = enabledSubjectCount;
    }
}
