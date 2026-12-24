package com.bory.outsource.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * 委外月度对账单生成入参。
 * <p>账期格式 yyyy-MM；生成时汇总该供应商账期内 reconcile_status='UNRECONCILED' 的费用行。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
public class OsStatementGenerateDTO
{
    /** 供应商ID */
    @NotNull(message = "供应商不能为空")
    private Long supplierId;

    /** 账期 yyyy-MM */
    @NotBlank(message = "账期不能为空")
    @Pattern(regexp = "\\s*\\d{4}-\\d{2}\\s*", message = "账期格式必须为 yyyy-MM")
    private String period;

    /** 备注 */
    private String remark;

    public Long getSupplierId()
    {
        return supplierId;
    }

    public void setSupplierId(Long supplierId)
    {
        this.supplierId = supplierId;
    }

    public String getPeriod()
    {
        return period;
    }

    public void setPeriod(String period)
    {
        this.period = period;
    }

    public String getRemark()
    {
        return remark;
    }

    public void setRemark(String remark)
    {
        this.remark = remark;
    }
}
