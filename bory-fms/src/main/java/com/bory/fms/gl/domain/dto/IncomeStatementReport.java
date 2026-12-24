package com.bory.fms.gl.domain.dto;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 利润表：标准行序的损益类科目小计，给出本期金额与本年累计两列。
 * <p>
 * 收入类按贷减借、成本费用类按借减贷（红字冲销记负数，天然递减）；
 * 本年累计为目标期间所在会计年度内、期间号不大于目标期间的各期合计，
 * 不依赖期末结转（结转只影响余额表，不影响本表口径）。
 */
public class IncomeStatementReport
{
    private Long periodId;

    private String periodName;

    private Integer fiscalYear;

    private String currencyCode;

    private List<Line> rows = new ArrayList<>();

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

    public Integer getFiscalYear()
    {
        return fiscalYear;
    }

    public void setFiscalYear(Integer fiscalYear)
    {
        this.fiscalYear = fiscalYear;
    }

    public String getCurrencyCode()
    {
        return currencyCode;
    }

    public void setCurrencyCode(String currencyCode)
    {
        this.currencyCode = currencyCode;
    }

    public List<Line> getRows()
    {
        return rows;
    }

    public void setRows(List<Line> rows)
    {
        this.rows = rows;
    }

    /** 报表行：level=1 为一/二/三/四类汇总行，level=2 为加/减明细行 */
    public static class Line
    {
        private String code;

        private String label;

        private int level;

        private BigDecimal currentAmount = BigDecimal.ZERO;

        private BigDecimal yearAmount = BigDecimal.ZERO;

        public String getCode()
        {
            return code;
        }

        public void setCode(String code)
        {
            this.code = code;
        }

        public String getLabel()
        {
            return label;
        }

        public void setLabel(String label)
        {
            this.label = label;
        }

        public int getLevel()
        {
            return level;
        }

        public void setLevel(int level)
        {
            this.level = level;
        }

        public BigDecimal getCurrentAmount()
        {
            return currentAmount;
        }

        public void setCurrentAmount(BigDecimal currentAmount)
        {
            this.currentAmount = currentAmount;
        }

        public BigDecimal getYearAmount()
        {
            return yearAmount;
        }

        public void setYearAmount(BigDecimal yearAmount)
        {
            this.yearAmount = yearAmount;
        }
    }
}
