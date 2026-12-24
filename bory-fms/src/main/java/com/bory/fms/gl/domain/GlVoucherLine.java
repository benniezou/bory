package com.bory.fms.gl.domain;

import java.math.BigDecimal;
import java.util.List;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import com.bory.fms.base.domain.FinanceBaseEntity;
@TableName("fm_gl_voucher_line")
public class GlVoucherLine extends FinanceBaseEntity
{
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("voucher_id")
    private Long voucherId;

    @TableField("line_no")
    private Integer lineNo;

    @TableField("subject_id")
    private Long subjectId;

    @TableField("summary")
    private String summary;

    @TableField("currency_code")
    private String currencyCode;

    @TableField("exchange_rate")
    private BigDecimal exchangeRate;

    @TableField("debit_amount")
    private BigDecimal debitAmount;

    @TableField("credit_amount")
    private BigDecimal creditAmount;

    @TableField("local_debit_amount")
    private BigDecimal localDebitAmount;

    @TableField("local_credit_amount")
    private BigDecimal localCreditAmount;

    @TableField("cash_flow_item_id")
    private Long cashFlowItemId;

    @TableField(exist = false)
    private String subjectCode;

    @TableField(exist = false)
    private String subjectName;

    @TableField(exist = false)
    private String cashFlowItemCode;

    @TableField(exist = false)
    private String cashFlowItemName;

    @TableField(exist = false)
    private String cashFlowCategory;

    @TableField(exist = false)
    private String cashFlowDirection;

    @TableField(exist = false)
    private List<GlVoucherLineAux> auxList;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public Long getVoucherId()
    {
        return voucherId;
    }

    public void setVoucherId(Long voucherId)
    {
        this.voucherId = voucherId;
    }

    public Integer getLineNo()
    {
        return lineNo;
    }

    public void setLineNo(Integer lineNo)
    {
        this.lineNo = lineNo;
    }

    public Long getSubjectId()
    {
        return subjectId;
    }

    public void setSubjectId(Long subjectId)
    {
        this.subjectId = subjectId;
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

    public BigDecimal getExchangeRate()
    {
        return exchangeRate;
    }

    public void setExchangeRate(BigDecimal exchangeRate)
    {
        this.exchangeRate = exchangeRate;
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

    public Long getCashFlowItemId()
    {
        return cashFlowItemId;
    }

    public void setCashFlowItemId(Long cashFlowItemId)
    {
        this.cashFlowItemId = cashFlowItemId;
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

    public String getCashFlowItemCode()
    {
        return cashFlowItemCode;
    }

    public void setCashFlowItemCode(String cashFlowItemCode)
    {
        this.cashFlowItemCode = cashFlowItemCode;
    }

    public String getCashFlowItemName()
    {
        return cashFlowItemName;
    }

    public void setCashFlowItemName(String cashFlowItemName)
    {
        this.cashFlowItemName = cashFlowItemName;
    }

    public String getCashFlowCategory()
    {
        return cashFlowCategory;
    }

    public void setCashFlowCategory(String cashFlowCategory)
    {
        this.cashFlowCategory = cashFlowCategory;
    }

    public String getCashFlowDirection()
    {
        return cashFlowDirection;
    }

    public void setCashFlowDirection(String cashFlowDirection)
    {
        this.cashFlowDirection = cashFlowDirection;
    }

    public List<GlVoucherLineAux> getAuxList()
    {
        return auxList;
    }

    public void setAuxList(List<GlVoucherLineAux> auxList)
    {
        this.auxList = auxList;
    }
}
