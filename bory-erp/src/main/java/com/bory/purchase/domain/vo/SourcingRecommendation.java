package com.bory.purchase.domain.vo;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.fasterxml.jackson.annotation.JsonFormat;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 选商试算推荐行
 * <p>
 * 一行 = 一个合格供应商物料在当前需求下的可比报价。含税单价由服务层统一折算
 * （不含税价 × (1 + 税率/100) ÷ 计价基数），预计金额 = 含税单价 × 建议采购量。
 * risk_level 分三档：OK 可下单 / WARN 可下单但有风险（交期紧、产能不足）/
 * BLOCK 不可下单（无有效价格、合约失效、供货资格非合格）。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
public class SourcingRecommendation
{
    /** 供货关系ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long supplierMaterialId;

    /** 供应商ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long supplierId;

    /** 供应商编码 */
    private String supplierCode;

    /** 供应商名称 */
    private String supplierName;

    /** 厂商料号 */
    private String supplierPartNo;

    /** 供货资格状态 */
    private String qualificationStatus;

    /** 是否优选供应商 */
    private Integer preferredFlag;

    /** 采购单位 */
    private String purchaseUom;

    /** 标准前置天数 */
    private Integer leadTime;

    /** 前置期类型 */
    private String leadTimeType;

    /** 最低采购量 */
    private BigDecimal minOrderQty;

    /** 采购倍数 */
    private BigDecimal orderMultiple;

    /** 月供应能力 */
    private BigDecimal monthlyCapacity;

    /** 建议采购量（按 MOQ/采购倍数圆整后） */
    private BigDecimal suggestQty;

    /** 命中的价格ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long priceId;

    /** 价格类型 */
    private String priceType;

    /** 原始报价（按计价基数） */
    private BigDecimal price;

    /** 价格计价单位 */
    private String priceUom;

    /** 计价数量基数 */
    private BigDecimal priceUnitQty;

    /** 是否含税 */
    private Integer taxIncluded;

    /** 税率（%） */
    private BigDecimal taxRate;

    /** 折算后的含税单价（每 1 个采购单位） */
    private BigDecimal taxIncludedPrice;

    /** 币别 */
    private String currency;

    /** 预计含税金额 = 含税单价 × 建议采购量 */
    private BigDecimal estimatedAmount;

    /** 来源合约ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long agreementId;

    /** 来源合约编号 */
    private String agreementNo;

    /** 价格有效期起 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate effectiveDate;

    /** 价格有效期止 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate expiryDate;

    /** 分配比例（%） */
    private BigDecimal allocationRate;

    /** 分配模式 */
    private String allocationMode;

    /** 采购优先级 */
    private Integer priority;

    /** 按前置期倒推的最晚下单日 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate latestOrderDate;

    /** 风险等级：OK / WARN / BLOCK */
    private String riskLevel;

    /** 风险说明 */
    private String riskMessage;

    /** 不可下单原因（BLOCK 时填充） */
    private String blockedReason;

    public Long getSupplierMaterialId() { return supplierMaterialId; }
    public void setSupplierMaterialId(Long supplierMaterialId) { this.supplierMaterialId = supplierMaterialId; }

    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }

    public String getSupplierCode() { return supplierCode; }
    public void setSupplierCode(String supplierCode) { this.supplierCode = supplierCode; }

    public String getSupplierName() { return supplierName; }
    public void setSupplierName(String supplierName) { this.supplierName = supplierName; }

    public String getSupplierPartNo() { return supplierPartNo; }
    public void setSupplierPartNo(String supplierPartNo) { this.supplierPartNo = supplierPartNo; }

    public String getQualificationStatus() { return qualificationStatus; }
    public void setQualificationStatus(String qualificationStatus) { this.qualificationStatus = qualificationStatus; }

    public Integer getPreferredFlag() { return preferredFlag; }
    public void setPreferredFlag(Integer preferredFlag) { this.preferredFlag = preferredFlag; }

    public String getPurchaseUom() { return purchaseUom; }
    public void setPurchaseUom(String purchaseUom) { this.purchaseUom = purchaseUom; }

    public Integer getLeadTime() { return leadTime; }
    public void setLeadTime(Integer leadTime) { this.leadTime = leadTime; }

    public String getLeadTimeType() { return leadTimeType; }
    public void setLeadTimeType(String leadTimeType) { this.leadTimeType = leadTimeType; }

    public BigDecimal getMinOrderQty() { return minOrderQty; }
    public void setMinOrderQty(BigDecimal minOrderQty) { this.minOrderQty = minOrderQty; }

    public BigDecimal getOrderMultiple() { return orderMultiple; }
    public void setOrderMultiple(BigDecimal orderMultiple) { this.orderMultiple = orderMultiple; }

    public BigDecimal getMonthlyCapacity() { return monthlyCapacity; }
    public void setMonthlyCapacity(BigDecimal monthlyCapacity) { this.monthlyCapacity = monthlyCapacity; }

    public BigDecimal getSuggestQty() { return suggestQty; }
    public void setSuggestQty(BigDecimal suggestQty) { this.suggestQty = suggestQty; }

    public Long getPriceId() { return priceId; }
    public void setPriceId(Long priceId) { this.priceId = priceId; }

    public String getPriceType() { return priceType; }
    public void setPriceType(String priceType) { this.priceType = priceType; }

    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }

    public String getPriceUom() { return priceUom; }
    public void setPriceUom(String priceUom) { this.priceUom = priceUom; }

    public BigDecimal getPriceUnitQty() { return priceUnitQty; }
    public void setPriceUnitQty(BigDecimal priceUnitQty) { this.priceUnitQty = priceUnitQty; }

    public Integer getTaxIncluded() { return taxIncluded; }
    public void setTaxIncluded(Integer taxIncluded) { this.taxIncluded = taxIncluded; }

    public BigDecimal getTaxRate() { return taxRate; }
    public void setTaxRate(BigDecimal taxRate) { this.taxRate = taxRate; }

    public BigDecimal getTaxIncludedPrice() { return taxIncludedPrice; }
    public void setTaxIncludedPrice(BigDecimal taxIncludedPrice) { this.taxIncludedPrice = taxIncludedPrice; }

    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }

    public BigDecimal getEstimatedAmount() { return estimatedAmount; }
    public void setEstimatedAmount(BigDecimal estimatedAmount) { this.estimatedAmount = estimatedAmount; }

    public Long getAgreementId() { return agreementId; }
    public void setAgreementId(Long agreementId) { this.agreementId = agreementId; }

    public String getAgreementNo() { return agreementNo; }
    public void setAgreementNo(String agreementNo) { this.agreementNo = agreementNo; }

    public LocalDate getEffectiveDate() { return effectiveDate; }
    public void setEffectiveDate(LocalDate effectiveDate) { this.effectiveDate = effectiveDate; }

    public LocalDate getExpiryDate() { return expiryDate; }
    public void setExpiryDate(LocalDate expiryDate) { this.expiryDate = expiryDate; }

    public BigDecimal getAllocationRate() { return allocationRate; }
    public void setAllocationRate(BigDecimal allocationRate) { this.allocationRate = allocationRate; }

    public String getAllocationMode() { return allocationMode; }
    public void setAllocationMode(String allocationMode) { this.allocationMode = allocationMode; }

    public Integer getPriority() { return priority; }
    public void setPriority(Integer priority) { this.priority = priority; }

    public LocalDate getLatestOrderDate() { return latestOrderDate; }
    public void setLatestOrderDate(LocalDate latestOrderDate) { this.latestOrderDate = latestOrderDate; }

    public String getRiskLevel() { return riskLevel; }
    public void setRiskLevel(String riskLevel) { this.riskLevel = riskLevel; }

    public String getRiskMessage() { return riskMessage; }
    public void setRiskMessage(String riskMessage) { this.riskMessage = riskMessage; }

    public String getBlockedReason() { return blockedReason; }
    public void setBlockedReason(String blockedReason) { this.blockedReason = blockedReason; }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("supplierMaterialId", getSupplierMaterialId())
                .append("supplierId", getSupplierId())
                .append("suggestQty", getSuggestQty())
                .append("priceType", getPriceType())
                .append("taxIncludedPrice", getTaxIncludedPrice())
                .append("riskLevel", getRiskLevel())
                .toString();
    }
}
