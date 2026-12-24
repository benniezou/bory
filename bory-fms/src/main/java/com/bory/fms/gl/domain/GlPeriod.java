package com.bory.fms.gl.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import com.bory.fms.base.domain.FinanceBaseEntity;
@TableName("fm_gl_period")
public class GlPeriod extends FinanceBaseEntity
{
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("fiscal_year")
    private Integer fiscalYear;

    @TableField("period_no")
    private Integer periodNo;

    @TableField("start_date")
    private LocalDate startDate;

    @TableField("end_date")
    private LocalDate endDate;

    @TableField("period_status")
    private String periodStatus;

    @TableField("opened_at")
    private LocalDateTime openedAt;

    @TableField("closed_at")
    private LocalDateTime closedAt;

    @TableField("closed_by")
    private Long closedBy;

    @TableField(exist = false)
    private String closeStatus;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public Integer getFiscalYear()
    {
        return fiscalYear;
    }

    public void setFiscalYear(Integer fiscalYear)
    {
        this.fiscalYear = fiscalYear;
    }

    public Integer getPeriodNo()
    {
        return periodNo;
    }

    public void setPeriodNo(Integer periodNo)
    {
        this.periodNo = periodNo;
    }

    public LocalDate getStartDate()
    {
        return startDate;
    }

    public void setStartDate(LocalDate startDate)
    {
        this.startDate = startDate;
    }

    public LocalDate getEndDate()
    {
        return endDate;
    }

    public void setEndDate(LocalDate endDate)
    {
        this.endDate = endDate;
    }

    public String getPeriodStatus()
    {
        return periodStatus;
    }

    public void setPeriodStatus(String periodStatus)
    {
        this.periodStatus = periodStatus;
    }

    public LocalDateTime getOpenedAt()
    {
        return openedAt;
    }

    public void setOpenedAt(LocalDateTime openedAt)
    {
        this.openedAt = openedAt;
    }

    public LocalDateTime getClosedAt()
    {
        return closedAt;
    }

    public void setClosedAt(LocalDateTime closedAt)
    {
        this.closedAt = closedAt;
    }

    public Long getClosedBy()
    {
        return closedBy;
    }

    public void setClosedBy(Long closedBy)
    {
        this.closedBy = closedBy;
    }

    public String getCloseStatus()
    {
        return closeStatus;
    }

    public void setCloseStatus(String closeStatus)
    {
        this.closeStatus = closeStatus;
    }
}
