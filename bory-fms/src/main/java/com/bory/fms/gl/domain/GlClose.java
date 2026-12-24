package com.bory.fms.gl.domain;

import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import com.bory.fms.base.domain.FinanceBaseEntity;
@TableName("fm_gl_close")
public class GlClose extends FinanceBaseEntity
{
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("period_id")
    private Long periodId;

    @TableField("close_status")
    private String closeStatus;

    @TableField("voucher_checked")
    private Integer voucherChecked;

    @TableField("ar_checked")
    private Integer arChecked;

    @TableField("ap_checked")
    private Integer apChecked;

    @TableField("cost_checked")
    private Integer costChecked;

    @TableField("cash_checked")
    private Integer cashChecked;

    @TableField("closed_by")
    private Long closedBy;

    @TableField("closed_at")
    private LocalDateTime closedAt;

    @TableField(exist = false)
    private String periodName;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public Long getPeriodId()
    {
        return periodId;
    }

    public void setPeriodId(Long periodId)
    {
        this.periodId = periodId;
    }

    public String getCloseStatus()
    {
        return closeStatus;
    }

    public void setCloseStatus(String closeStatus)
    {
        this.closeStatus = closeStatus;
    }

    public Integer getVoucherChecked()
    {
        return voucherChecked;
    }

    public void setVoucherChecked(Integer voucherChecked)
    {
        this.voucherChecked = voucherChecked;
    }

    public Integer getArChecked()
    {
        return arChecked;
    }

    public void setArChecked(Integer arChecked)
    {
        this.arChecked = arChecked;
    }

    public Integer getApChecked()
    {
        return apChecked;
    }

    public void setApChecked(Integer apChecked)
    {
        this.apChecked = apChecked;
    }

    public Integer getCostChecked()
    {
        return costChecked;
    }

    public void setCostChecked(Integer costChecked)
    {
        this.costChecked = costChecked;
    }

    public Integer getCashChecked()
    {
        return cashChecked;
    }

    public void setCashChecked(Integer cashChecked)
    {
        this.cashChecked = cashChecked;
    }

    public Long getClosedBy()
    {
        return closedBy;
    }

    public void setClosedBy(Long closedBy)
    {
        this.closedBy = closedBy;
    }

    public LocalDateTime getClosedAt()
    {
        return closedAt;
    }

    public void setClosedAt(LocalDateTime closedAt)
    {
        this.closedAt = closedAt;
    }

    public String getPeriodName()
    {
        return periodName;
    }

    public void setPeriodName(String periodName)
    {
        this.periodName = periodName;
    }
}
