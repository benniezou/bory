package com.bory.fms.gl.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import com.bory.fms.base.domain.FinanceBaseEntity;
@TableName("fm_gl_ledger")
public class GlLedger extends FinanceBaseEntity
{
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("voucher_line_id")
    private Long voucherLineId;

    @TableField("voucher_id")
    private Long voucherId;

    @TableField("period_id")
    private Long periodId;

    @TableField("subject_id")
    private Long subjectId;

    @TableField("voucher_date")
    private LocalDate voucherDate;

    @TableField("currency_code")
    private String currencyCode;

    @TableField("debit_amount")
    private BigDecimal debitAmount;

    @TableField("credit_amount")
    private BigDecimal creditAmount;

    @TableField("local_debit_amount")
    private BigDecimal localDebitAmount;

    @TableField("local_credit_amount")
    private BigDecimal localCreditAmount;

    @TableField(exist = false)
    private String subjectCode;

    @TableField(exist = false)
    private String subjectName;

    @TableField(exist = false)
    private String voucherNo;

    @TableField(exist = false)
    private Integer lineNo;

    @TableField(exist = false)
    private String summary;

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

    public Long getVoucherLineId()
    {
        return voucherLineId;
    }

    public void setVoucherLineId(Long voucherLineId)
    {
        this.voucherLineId = voucherLineId;
    }

    public Long getVoucherId()
    {
        return voucherId;
    }

    public void setVoucherId(Long voucherId)
    {
        this.voucherId = voucherId;
    }

    public Long getPeriodId()
    {
        return periodId;
    }

    public void setPeriodId(Long periodId)
    {
        this.periodId = periodId;
    }

    public Long getSubjectId()
    {
        return subjectId;
    }

    public void setSubjectId(Long subjectId)
    {
        this.subjectId = subjectId;
    }

    public LocalDate getVoucherDate()
    {
        return voucherDate;
    }

    public void setVoucherDate(LocalDate voucherDate)
    {
        this.voucherDate = voucherDate;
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

    public String getPeriodName()
    {
        return periodName;
    }

    public void setPeriodName(String periodName)
    {
        this.periodName = periodName;
    }
}
