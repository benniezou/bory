package com.bory.fms.domain.dto;

import java.util.ArrayList;
import java.util.List;
import com.bory.fms.domain.FmGlBalance;

/**
 * 总账：同一会计年度内逐期间的科目余额行（periodNo 升序）。
 * <p>
 * 数据来自 fm_gl_balance 已物化行：某期间没有任何过账且未重算时该期间无行，
 * 报表如实缺行而不是伪造结转行（期间连续性由余额重算/过账保证）。
 */
public class GeneralLedgerReport
{
    private Integer fiscalYear;

    private Long subjectId;

    private String currencyCode;

    private List<FmGlBalance> rows = new ArrayList<>();

    public Integer getFiscalYear()
    {
        return fiscalYear;
    }

    public void setFiscalYear(Integer fiscalYear)
    {
        this.fiscalYear = fiscalYear;
    }

    public Long getSubjectId()
    {
        return subjectId;
    }

    public void setSubjectId(Long subjectId)
    {
        this.subjectId = subjectId;
    }

    public String getCurrencyCode()
    {
        return currencyCode;
    }

    public void setCurrencyCode(String currencyCode)
    {
        this.currencyCode = currencyCode;
    }

    public List<FmGlBalance> getRows()
    {
        return rows;
    }

    public void setRows(List<FmGlBalance> rows)
    {
        this.rows = rows;
    }
}
