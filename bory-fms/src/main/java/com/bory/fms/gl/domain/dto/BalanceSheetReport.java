package com.bory.fms.gl.domain.dto;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 资产负债表：资产 / 负债 / 所有者权益三段，每行给年初数与期末数。
 * <p>
 * 数据源为 fm_gl_balance 本位币行；年初取会计年度内最早期间的期初，
 * 期末取目标期间期末。未分配利润 = 4103 + 4104 + 本年累计未结转损益
 * （PROFIT 类科目贷减借累计），因此期末口径在年末结转前后均连续；
 * 年初口径只含 4103/4104，上一会计年度未做年末结转时年初未分配利润会偏低。
 */
public class BalanceSheetReport
{
    private Long periodId;

    private String periodName;

    private Integer fiscalYear;

    private String currencyCode;

    private List<Line> assets = new ArrayList<>();

    private List<Line> liabilities = new ArrayList<>();

    private List<Line> equity = new ArrayList<>();

    private boolean openingBalanced;

    private boolean endingBalanced;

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

    public List<Line> getAssets()
    {
        return assets;
    }

    public void setAssets(List<Line> assets)
    {
        this.assets = assets;
    }

    public List<Line> getLiabilities()
    {
        return liabilities;
    }

    public void setLiabilities(List<Line> liabilities)
    {
        this.liabilities = liabilities;
    }

    public List<Line> getEquity()
    {
        return equity;
    }

    public void setEquity(List<Line> equity)
    {
        this.equity = equity;
    }

    public boolean isOpeningBalanced()
    {
        return openingBalanced;
    }

    public void setOpeningBalanced(boolean openingBalanced)
    {
        this.openingBalanced = openingBalanced;
    }

    public boolean isEndingBalanced()
    {
        return endingBalanced;
    }

    public void setEndingBalanced(boolean endingBalanced)
    {
        this.endingBalanced = endingBalanced;
    }

    /** 报表行：level=1 为小计/合计行，level=2 为明细行 */
    public static class Line
    {
        private String code;

        private String label;

        private int level;

        private BigDecimal openingAmount = BigDecimal.ZERO;

        private BigDecimal endingAmount = BigDecimal.ZERO;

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

        public BigDecimal getOpeningAmount()
        {
            return openingAmount;
        }

        public void setOpeningAmount(BigDecimal openingAmount)
        {
            this.openingAmount = openingAmount;
        }

        public BigDecimal getEndingAmount()
        {
            return endingAmount;
        }

        public void setEndingAmount(BigDecimal endingAmount)
        {
            this.endingAmount = endingAmount;
        }
    }
}
