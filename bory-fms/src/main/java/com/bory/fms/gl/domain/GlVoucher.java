package com.bory.fms.gl.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import com.bory.fms.base.domain.FinanceBaseEntity;
@TableName("fm_gl_voucher")
public class GlVoucher extends FinanceBaseEntity
{
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("voucher_no")
    private String voucherNo;

    @TableField("voucher_date")
    private LocalDate voucherDate;

    @TableField("period_id")
    private Long periodId;

    @TableField("voucher_type")
    private String voucherType;

    @TableField("source_type")
    private String sourceType;

    @TableField("source_id")
    private Long sourceId;

    @TableField("summary")
    private String summary;

    @TableField("total_debit")
    private BigDecimal totalDebit;

    @TableField("total_credit")
    private BigDecimal totalCredit;

    @TableField("status")
    private String status;

    @TableField("reviewer_id")
    private Long reviewerId;

    @TableField("reviewed_at")
    private LocalDateTime reviewedAt;

    @TableField("poster_id")
    private Long posterId;

    @TableField("posted_at")
    private LocalDateTime postedAt;

    @TableField("reversal_voucher_id")
    private Long reversalVoucherId;

    @TableField(exist = false)
    private String periodName;

    @TableField(exist = false)
    private Integer lineCount;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public String getVoucherNo()
    {
        return voucherNo;
    }

    public void setVoucherNo(String voucherNo)
    {
        this.voucherNo = voucherNo;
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

    public String getVoucherType()
    {
        return voucherType;
    }

    public void setVoucherType(String voucherType)
    {
        this.voucherType = voucherType;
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

    public String getSummary()
    {
        return summary;
    }

    public void setSummary(String summary)
    {
        this.summary = summary;
    }

    public BigDecimal getTotalDebit()
    {
        return totalDebit;
    }

    public void setTotalDebit(BigDecimal totalDebit)
    {
        this.totalDebit = totalDebit;
    }

    public BigDecimal getTotalCredit()
    {
        return totalCredit;
    }

    public void setTotalCredit(BigDecimal totalCredit)
    {
        this.totalCredit = totalCredit;
    }

    public String getStatus()
    {
        return status;
    }

    public void setStatus(String status)
    {
        this.status = status;
    }

    public Long getReviewerId()
    {
        return reviewerId;
    }

    public void setReviewerId(Long reviewerId)
    {
        this.reviewerId = reviewerId;
    }

    public LocalDateTime getReviewedAt()
    {
        return reviewedAt;
    }

    public void setReviewedAt(LocalDateTime reviewedAt)
    {
        this.reviewedAt = reviewedAt;
    }

    public Long getPosterId()
    {
        return posterId;
    }

    public void setPosterId(Long posterId)
    {
        this.posterId = posterId;
    }

    public LocalDateTime getPostedAt()
    {
        return postedAt;
    }

    public void setPostedAt(LocalDateTime postedAt)
    {
        this.postedAt = postedAt;
    }

    public Long getReversalVoucherId()
    {
        return reversalVoucherId;
    }

    public void setReversalVoucherId(Long reversalVoucherId)
    {
        this.reversalVoucherId = reversalVoucherId;
    }

    public String getPeriodName()
    {
        return periodName;
    }

    public void setPeriodName(String periodName)
    {
        this.periodName = periodName;
    }

    public Integer getLineCount()
    {
        return lineCount;
    }

    public void setLineCount(Integer lineCount)
    {
        this.lineCount = lineCount;
    }
}
