package com.bory.fms.gl.domain.dto;

import jakarta.validation.constraints.NotNull;

public class CloseRequest
{
    @NotNull(message = "会计期间不能为空")
    private Long periodId;

    private String reason;

    public Long getPeriodId()
    {
        return periodId;
    }

    public void setPeriodId(Long periodId)
    {
        this.periodId = periodId;
    }

    public String getReason()
    {
        return reason;
    }

    public void setReason(String reason)
    {
        this.reason = reason;
    }
}
