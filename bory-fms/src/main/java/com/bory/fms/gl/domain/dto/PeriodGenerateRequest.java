package com.bory.fms.gl.domain.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public class PeriodGenerateRequest
{
    @NotNull(message = "会计年度必须在 2000 到 2100 之间")
    @Min(value = 2000, message = "会计年度必须在 2000 到 2100 之间")
    @Max(value = 2100, message = "会计年度必须在 2000 到 2100 之间")
    private Integer fiscalYear;

    public Integer getFiscalYear()
    {
        return fiscalYear;
    }

    public void setFiscalYear(Integer fiscalYear)
    {
        this.fiscalYear = fiscalYear;
    }
}
