package com.bory.fms.gl.domain;

import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import com.bory.fms.base.domain.FinanceBaseEntity;
@TableName("fm_gl_close_log")
public class GlCloseLog extends FinanceBaseEntity
{
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("period_id")
    private Long periodId;

    @TableField("action_type")
    private String actionType;

    @TableField("action_reason")
    private String actionReason;

    @TableField("operator_id")
    private Long operatorId;

    @TableField("action_at")
    private LocalDateTime actionAt;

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

    public String getActionType()
    {
        return actionType;
    }

    public void setActionType(String actionType)
    {
        this.actionType = actionType;
    }

    public String getActionReason()
    {
        return actionReason;
    }

    public void setActionReason(String actionReason)
    {
        this.actionReason = actionReason;
    }

    public Long getOperatorId()
    {
        return operatorId;
    }

    public void setOperatorId(Long operatorId)
    {
        this.operatorId = operatorId;
    }

    public LocalDateTime getActionAt()
    {
        return actionAt;
    }

    public void setActionAt(LocalDateTime actionAt)
    {
        this.actionAt = actionAt;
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
