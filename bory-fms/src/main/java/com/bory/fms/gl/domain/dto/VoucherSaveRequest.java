package com.bory.fms.gl.domain.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public class VoucherSaveRequest
{
    private Long id;

    private String voucherType;

    @NotNull(message = "凭证日期不能为空")
    private LocalDate voucherDate;

    @NotBlank(message = "凭证摘要不能为空")
    @Size(max = 500, message = "凭证摘要不能超过 500 字")
    private String summary;

    private Integer version;

    @NotNull(message = "凭证至少需要两条分录")
    @Size(min = 2, message = "凭证至少需要两条分录")
    private List<VoucherLineRequest> lines;

    @Valid
    private VoucherSourceRequest source;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public String getVoucherType()
    {
        return voucherType;
    }

    public void setVoucherType(String voucherType)
    {
        this.voucherType = voucherType;
    }

    public LocalDate getVoucherDate()
    {
        return voucherDate;
    }

    public void setVoucherDate(LocalDate voucherDate)
    {
        this.voucherDate = voucherDate;
    }

    public String getSummary()
    {
        return summary;
    }

    public void setSummary(String summary)
    {
        this.summary = summary;
    }

    public Integer getVersion()
    {
        return version;
    }

    public void setVersion(Integer version)
    {
        this.version = version;
    }

    public List<VoucherLineRequest> getLines()
    {
        return lines;
    }

    public void setLines(List<VoucherLineRequest> lines)
    {
        this.lines = lines;
    }

    public VoucherSourceRequest getSource()
    {
        return source;
    }

    public void setSource(VoucherSourceRequest source)
    {
        this.source = source;
    }

    public static class VoucherLineRequest
    {
        private Integer lineNo;

        private Long subjectId;

        private String summary;

        private String currencyCode;

        private BigDecimal exchangeRate;

        private BigDecimal debitAmount;

        private BigDecimal creditAmount;

        private Long cashFlowItemId;

        private List<VoucherAuxRequest> auxList;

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

        public Long getCashFlowItemId()
        {
            return cashFlowItemId;
        }

        public void setCashFlowItemId(Long cashFlowItemId)
        {
            this.cashFlowItemId = cashFlowItemId;
        }

        public List<VoucherAuxRequest> getAuxList()
        {
            return auxList;
        }

        public void setAuxList(List<VoucherAuxRequest> auxList)
        {
            this.auxList = auxList;
        }
    }

    public static class VoucherAuxRequest
    {
        private Long auxiliaryTypeId;

        private Long auxiliaryItemId;

        public Long getAuxiliaryTypeId()
        {
            return auxiliaryTypeId;
        }

        public void setAuxiliaryTypeId(Long auxiliaryTypeId)
        {
            this.auxiliaryTypeId = auxiliaryTypeId;
        }

        public Long getAuxiliaryItemId()
        {
            return auxiliaryItemId;
        }

        public void setAuxiliaryItemId(Long auxiliaryItemId)
        {
            this.auxiliaryItemId = auxiliaryItemId;
        }
    }

    /** 来源单据登记：sourceKey 由服务端按 来源系统:来源类型:来源单号 生成，提交值仅允许与之一致 */
    public static class VoucherSourceRequest
    {
        @Size(max = 50, message = "来源系统不能超过 50 字")
        private String sourceSystem;

        @Size(max = 50, message = "来源业务类型不能超过 50 字")
        private String sourceType;

        private Long sourceId;

        private Long sourceLineId;

        @Size(max = 100, message = "来源单据编号不能超过 100 字")
        private String sourceNo;

        @Size(max = 180, message = "来源唯一键不能超过 180 字")
        private String sourceKey;

        public String getSourceSystem()
        {
            return sourceSystem;
        }

        public void setSourceSystem(String sourceSystem)
        {
            this.sourceSystem = sourceSystem;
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

        public Long getSourceLineId()
        {
            return sourceLineId;
        }

        public void setSourceLineId(Long sourceLineId)
        {
            this.sourceLineId = sourceLineId;
        }

        public String getSourceNo()
        {
            return sourceNo;
        }

        public void setSourceNo(String sourceNo)
        {
            this.sourceNo = sourceNo;
        }

        public String getSourceKey()
        {
            return sourceKey;
        }

        public void setSourceKey(String sourceKey)
        {
            this.sourceKey = sourceKey;
        }
    }
}
