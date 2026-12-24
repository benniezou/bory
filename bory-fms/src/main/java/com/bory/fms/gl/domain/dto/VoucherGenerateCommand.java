package com.bory.fms.gl.domain.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * 业务单据自动生成凭证的命令：来源标识用于追溯与幂等，variables 为模板取数变量。
 * <p>
 * periodId 可空：为空时由 voucherDate 经期间服务（fm_gl_period 起止日期）推导，
 * 与手工录入口径一致；显式传值时仅在日期落在该期间内才采用。
 */
public class VoucherGenerateCommand
{
    @NotBlank(message = "来源系统不能为空")
    private String sourceSystem;

    @NotBlank(message = "来源业务类型不能为空")
    private String sourceType;

    @NotNull(message = "来源单据ID不能为空")
    private Long sourceId;

    @NotBlank(message = "来源单据编号不能为空")
    private String sourceNo;

    @NotNull(message = "凭证日期不能为空")
    private LocalDate voucherDate;

    private Long periodId;

    private String summary;

    /** 操作人（无登录态的定时任务/内部调用传入，用于审计列；为空时回落登录态或 system） */
    private String operator;

    /** 模板取数变量：变量名 -> 金额，表达式与摘要占位都从这里取值 */
    private Map<String, BigDecimal> variables;

    /**
     * 单据金额（借方合计口径）：调用方已知业务单据金额时传入，生成与幂等命中都按它复核，
     * 防止返回的凭证与本单金额脱节（BORY-12-0338）。为空表示不校验。
     */
    private BigDecimal expectedAmount;

    public BigDecimal getExpectedAmount()
    {
        return expectedAmount;
    }

    public void setExpectedAmount(BigDecimal expectedAmount)
    {
        this.expectedAmount = expectedAmount;
    }

    public String getSourceSystem()
    {
        return sourceSystem;
    }

    public void setSourceSystem(String sourceSystem)
    {
        this.sourceSystem = sourceSystem;
    }

    public String getSourceType()
    {
        return sourceType;
    }

    public void setSourceType(String sourceType)
    {
        this.sourceType = sourceType;
    }

    public Long getSourceId()
    {
        return sourceId;
    }

    public void setSourceId(Long sourceId)
    {
        this.sourceId = sourceId;
    }

    public String getSourceNo()
    {
        return sourceNo;
    }

    public void setSourceNo(String sourceNo)
    {
        this.sourceNo = sourceNo;
    }

    public LocalDate getVoucherDate()
    {
        return voucherDate;
    }

    public void setVoucherDate(LocalDate voucherDate)
    {
        this.voucherDate = voucherDate;
    }

    public Long getPeriodId()
    {
        return periodId;
    }

    public void setPeriodId(Long periodId)
    {
        this.periodId = periodId;
    }

    public String getSummary()
    {
        return summary;
    }

    public void setSummary(String summary)
    {
        this.summary = summary;
    }

    public String getOperator()
    {
        return operator;
    }

    public void setOperator(String operator)
    {
        this.operator = operator;
    }

    public Map<String, BigDecimal> getVariables()
    {
        return variables;
    }

    public void setVariables(Map<String, BigDecimal> variables)
    {
        this.variables = variables;
    }
}
