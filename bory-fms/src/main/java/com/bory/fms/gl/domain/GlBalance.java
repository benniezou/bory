package com.bory.fms.gl.domain;

import java.math.BigDecimal;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import com.bory.fms.base.domain.FinanceBaseEntity;
@TableName("fm_gl_balance")
public class GlBalance extends FinanceBaseEntity
{
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("period_id")
    private Long periodId;

    @TableField("subject_id")
    private Long subjectId;

    @TableField("currency_code")
    private String currencyCode;

    @TableField("opening_debit")
    private BigDecimal openingDebit;

    @TableField("opening_credit")
    private BigDecimal openingCredit;

    @TableField("period_debit")
    private BigDecimal periodDebit;

    @TableField("period_credit")
    private BigDecimal periodCredit;

    @TableField("ending_debit")
    private BigDecimal endingDebit;

    @TableField("ending_credit")
    private BigDecimal endingCredit;

    @TableField(exist = false)
    private String subjectCode;

    @TableField(exist = false)
    private String subjectName;

    @TableField(exist = false)
    private String subjectCategory;

    @TableField(exist = false)
    private String balanceDirection;

    @TableField(exist = false)
    private Integer isLeaf;

    @TableField(exist = false)
    private String periodName;

    @TableField(exist = false)
    private Integer periodNo;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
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

    public String getCurrencyCode()
    {
        return currencyCode;
    }

    public void setCurrencyCode(String currencyCode)
    {
        this.currencyCode = currencyCode;
    }

    public BigDecimal getOpeningDebit()
    {
        return openingDebit;
    }

    public void setOpeningDebit(BigDecimal openingDebit)
    {
        this.openingDebit = openingDebit;
    }

    public BigDecimal getOpeningCredit()
    {
        return openingCredit;
    }

    public void setOpeningCredit(BigDecimal openingCredit)
    {
        this.openingCredit = openingCredit;
    }

    public BigDecimal getPeriodDebit()
    {
        return periodDebit;
    }

    public void setPeriodDebit(BigDecimal periodDebit)
    {
        this.periodDebit = periodDebit;
    }

    public BigDecimal getPeriodCredit()
    {
        return periodCredit;
    }

    public void setPeriodCredit(BigDecimal periodCredit)
    {
        this.periodCredit = periodCredit;
    }

    public BigDecimal getEndingDebit()
    {
        return endingDebit;
    }

    public void setEndingDebit(BigDecimal endingDebit)
    {
        this.endingDebit = endingDebit;
    }

    public BigDecimal getEndingCredit()
    {
        return endingCredit;
    }

    public void setEndingCredit(BigDecimal endingCredit)
    {
        this.endingCredit = endingCredit;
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

    public String getSubjectCategory()
    {
        return subjectCategory;
    }

    public void setSubjectCategory(String subjectCategory)
    {
        this.subjectCategory = subjectCategory;
    }

    public String getBalanceDirection()
    {
        return balanceDirection;
    }

    public void setBalanceDirection(String balanceDirection)
    {
        this.balanceDirection = balanceDirection;
    }

    public Integer getIsLeaf()
    {
        return isLeaf;
    }

    public void setIsLeaf(Integer isLeaf)
    {
        this.isLeaf = isLeaf;
    }

    public String getPeriodName()
    {
        return periodName;
    }

    public void setPeriodName(String periodName)
    {
        this.periodName = periodName;
    }

    public Integer getPeriodNo()
    {
        return periodNo;
    }

    public void setPeriodNo(Integer periodNo)
    {
        this.periodNo = periodNo;
    }
}
