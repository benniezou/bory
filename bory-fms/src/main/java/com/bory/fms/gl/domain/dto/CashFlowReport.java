package com.bory.fms.gl.domain.dto;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 现金流量表（直接法）：按现金流量项目 × 流入/流出汇总，分本期与本年累计两列。
 * <p>
 * 只统计凭证行上已标注 cash_flow_item_id 的分录，金额取本位币；流入按借减贷、
 * 流出按贷减借（红字冲销为负数）。三类活动各自给出流入小计、流出小计与净额，
 * 净增加额 = 三类净额之和。未标注现金流项目时各段全为零，属数据未录入而非报表缺陷。
 */
public class CashFlowReport
{
    private Long periodId;

    private String periodName;

    private Integer fiscalYear;

    private String currencyCode;

    private Section current = new Section();

    private Section yearToDate = new Section();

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

    public Section getCurrent()
    {
        return current;
    }

    public void setCurrent(Section current)
    {
        this.current = current;
    }

    public Section getYearToDate()
    {
        return yearToDate;
    }

    public void setYearToDate(Section yearToDate)
    {
        this.yearToDate = yearToDate;
    }

    public static class Section
    {
        private List<Item> items = new ArrayList<>();

        private BigDecimal operatingInflow = BigDecimal.ZERO;

        private BigDecimal operatingOutflow = BigDecimal.ZERO;

        private BigDecimal operatingNet = BigDecimal.ZERO;

        private BigDecimal investingInflow = BigDecimal.ZERO;

        private BigDecimal investingOutflow = BigDecimal.ZERO;

        private BigDecimal investingNet = BigDecimal.ZERO;

        private BigDecimal financingInflow = BigDecimal.ZERO;

        private BigDecimal financingOutflow = BigDecimal.ZERO;

        private BigDecimal financingNet = BigDecimal.ZERO;

        private BigDecimal netIncrease = BigDecimal.ZERO;

        public List<Item> getItems()
        {
            return items;
        }

        public void setItems(List<Item> items)
        {
            this.items = items;
        }

        public BigDecimal getOperatingInflow()
        {
            return operatingInflow;
        }

        public void setOperatingInflow(BigDecimal operatingInflow)
        {
            this.operatingInflow = operatingInflow;
        }

        public BigDecimal getOperatingOutflow()
        {
            return operatingOutflow;
        }

        public void setOperatingOutflow(BigDecimal operatingOutflow)
        {
            this.operatingOutflow = operatingOutflow;
        }

        public BigDecimal getOperatingNet()
        {
            return operatingNet;
        }

        public void setOperatingNet(BigDecimal operatingNet)
        {
            this.operatingNet = operatingNet;
        }

        public BigDecimal getInvestingInflow()
        {
            return investingInflow;
        }

        public void setInvestingInflow(BigDecimal investingInflow)
        {
            this.investingInflow = investingInflow;
        }

        public BigDecimal getInvestingOutflow()
        {
            return investingOutflow;
        }

        public void setInvestingOutflow(BigDecimal investingOutflow)
        {
            this.investingOutflow = investingOutflow;
        }

        public BigDecimal getInvestingNet()
        {
            return investingNet;
        }

        public void setInvestingNet(BigDecimal investingNet)
        {
            this.investingNet = investingNet;
        }

        public BigDecimal getFinancingInflow()
        {
            return financingInflow;
        }

        public void setFinancingInflow(BigDecimal financingInflow)
        {
            this.financingInflow = financingInflow;
        }

        public BigDecimal getFinancingOutflow()
        {
            return financingOutflow;
        }

        public void setFinancingOutflow(BigDecimal financingOutflow)
        {
            this.financingOutflow = financingOutflow;
        }

        public BigDecimal getFinancingNet()
        {
            return financingNet;
        }

        public void setFinancingNet(BigDecimal financingNet)
        {
            this.financingNet = financingNet;
        }

        public BigDecimal getNetIncrease()
        {
            return netIncrease;
        }

        public void setNetIncrease(BigDecimal netIncrease)
        {
            this.netIncrease = netIncrease;
        }
    }

    public static class Item
    {
        private String itemCode;

        private String itemName;

        private String cashFlowCategory;

        private String direction;

        private BigDecimal amount = BigDecimal.ZERO;

        public String getItemCode()
        {
            return itemCode;
        }

        public void setItemCode(String itemCode)
        {
            this.itemCode = itemCode;
        }

        public String getItemName()
        {
            return itemName;
        }

        public void setItemName(String itemName)
        {
            this.itemName = itemName;
        }

        public String getCashFlowCategory()
        {
            return cashFlowCategory;
        }

        public void setCashFlowCategory(String cashFlowCategory)
        {
            this.cashFlowCategory = cashFlowCategory;
        }

        public String getDirection()
        {
            return direction;
        }

        public void setDirection(String direction)
        {
            this.direction = direction;
        }

        public BigDecimal getAmount()
        {
            return amount;
        }

        public void setAmount(BigDecimal amount)
        {
            this.amount = amount;
        }
    }
}
