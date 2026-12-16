package com.bory.fms.gl.domain.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * 明细账（按科目）：期初余额 + 逐行发生额与余额 + 期末余额。
 * <p>
 * 口径：currencyCode 为空表示全部币种合并为本位币——发生额取本地金额、
 * 期初取该科目本位币（CNY）余额行；指定币种时只取该币种分录、金额取原币、
 * 期初取该币种余额行。余额方向按借贷净额天然方向展示（借正贷负），
 * 科目方向仅用于净额为零时的默认方向。
 */
public class SubsidiaryLedgerReport
{
    private Long periodId;

    private String periodName;

    private Long subjectId;

    private String subjectCode;

    private String subjectName;

    /** 科目配置的余额方向（DEBIT/CREDIT），净额为零时沿用 */
    private String balanceDirection;

    /** 报表口径币种：null 表示全部币种合并（本位币口径） */
    private String currencyCode;

    private String openingDirection;

    private BigDecimal openingBalance = BigDecimal.ZERO;

    private List<Row> rows = new ArrayList<>();

    private String closingDirection;

    private BigDecimal closingBalance = BigDecimal.ZERO;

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

    public Long getSubjectId()
    {
        return subjectId;
    }

    public void setSubjectId(Long subjectId)
    {
        this.subjectId = subjectId;
    }

    public String getSubjectCode()
    {
        return subjectCode;
    }

    public void setSubjectCode(String subjectCode)
    {
        this.subjectCode = subjectCode;
    }

    public String getSubjectName()
    {
        return subjectName;
    }

    public void setSubjectName(String subjectName)
    {
        this.subjectName = subjectName;
    }

    public String getBalanceDirection()
    {
        return balanceDirection;
    }

    public void setBalanceDirection(String balanceDirection)
    {
        this.balanceDirection = balanceDirection;
    }

    public String getCurrencyCode()
    {
        return currencyCode;
    }

    public void setCurrencyCode(String currencyCode)
    {
        this.currencyCode = currencyCode;
    }

    public String getOpeningDirection()
    {
        return openingDirection;
    }

    public void setOpeningDirection(String openingDirection)
    {
        this.openingDirection = openingDirection;
    }

    public BigDecimal getOpeningBalance()
    {
        return openingBalance;
    }

    public void setOpeningBalance(BigDecimal openingBalance)
    {
        this.openingBalance = openingBalance;
    }

    public List<Row> getRows()
    {
        return rows;
    }

    public void setRows(List<Row> rows)
    {
        this.rows = rows;
    }

    public String getClosingDirection()
    {
        return closingDirection;
    }

    public void setClosingDirection(String closingDirection)
    {
        this.closingDirection = closingDirection;
    }

    public BigDecimal getClosingBalance()
    {
        return closingBalance;
    }

    public void setClosingBalance(BigDecimal closingBalance)
    {
        this.closingBalance = closingBalance;
    }

    public static class Row
    {
        private LocalDate voucherDate;

        private String voucherNo;

        private Integer lineNo;

        private String summary;

        private String currencyCode;

        private BigDecimal debitAmount = BigDecimal.ZERO;

        private BigDecimal creditAmount = BigDecimal.ZERO;

        private BigDecimal localDebitAmount = BigDecimal.ZERO;

        private BigDecimal localCreditAmount = BigDecimal.ZERO;

        /** 本行过账后的余额方向（借正贷负；净额为零时取科目方向） */
        private String direction;

        /** 本行过账后的余额绝对值（合并口径为本位币，单币种口径为该币种原币） */
        private BigDecimal balance = BigDecimal.ZERO;

        public LocalDate getVoucherDate()
        {
            return voucherDate;
        }

        public void setVoucherDate(LocalDate voucherDate)
        {
            this.voucherDate = voucherDate;
        }

        public String getVoucherNo()
        {
            return voucherNo;
        }

        public void setVoucherNo(String voucherNo)
        {
            this.voucherNo = voucherNo;
        }

        public Integer getLineNo()
        {
            return lineNo;
        }

        public void setLineNo(Integer lineNo)
        {
            this.lineNo = lineNo;
        }

        public String getSummary()
        {
            return summary;
        }

        public void setSummary(String summary)
        {
            this.summary = summary;
        }

        public String getCurrencyCode()
        {
            return currencyCode;
        }

        public void setCurrencyCode(String currencyCode)
        {
            this.currencyCode = currencyCode;
        }

        public BigDecimal getDebitAmount()
        {
            return debitAmount;
        }

        public void setDebitAmount(BigDecimal debitAmount)
        {
            this.debitAmount = debitAmount;
        }

        public BigDecimal getCreditAmount()
        {
            return creditAmount;
        }

        public void setCreditAmount(BigDecimal creditAmount)
        {
            this.creditAmount = creditAmount;
        }

        public BigDecimal getLocalDebitAmount()
        {
            return localDebitAmount;
        }

        public void setLocalDebitAmount(BigDecimal localDebitAmount)
        {
            this.localDebitAmount = localDebitAmount;
        }

        public BigDecimal getLocalCreditAmount()
        {
            return localCreditAmount;
        }

        public void setLocalCreditAmount(BigDecimal localCreditAmount)
        {
            this.localCreditAmount = localCreditAmount;
        }

        public String getDirection()
        {
            return direction;
        }

        public void setDirection(String direction)
        {
            this.direction = direction;
        }

        public BigDecimal getBalance()
        {
            return balance;
        }

        public void setBalance(BigDecimal balance)
        {
            this.balance = balance;
        }
    }
}
