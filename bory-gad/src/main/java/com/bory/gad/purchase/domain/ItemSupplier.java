package com.bory.gad.purchase.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 行政物品供应商关联（表 gad_item_supplier，GAD-02.1.2）。
 *
 * <p>一条记录 = 一个物品 × 一个供应商（D01/D03）。供应商主档归供应商模块，
 * GAD 只存 {@code supplier_id} 引用，不建主档。
 *
 * <p>合作状态四态（02.1.2 §7）：PENDING 待确认 / ACTIVE 合作中 / SUSPENDED 暂停 / TERMINATED 终止（终态）。
 * 注：DDL 列注释只写 ACTIVE/DISABLED，与 02.1.2 冻结口径（四态）不一致，
 * 且 {@code terminated_at/terminate_reason} 列仅四态才用得上，实现按文档四态落地（已写进交付报告）。
 *
 * <p>本表没有 version_no / del_flag（唯一键 {@code uk_gad_item_supplier(company_id,item_id,supplier_id)}
 * 不含 del_flag，终止后重开须新建记录，SV-E08），因此不加 @Version / @TableLogic，
 * 状态流转走带归属谓词的裸 SQL 条件更新。
 */
@TableName("gad_item_supplier")
public class ItemSupplier implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("item_id")
    private Long itemId;

    @TableField("supplier_id")
    private Long supplierId;

    @TableField("supplier_item_code")
    private String supplierItemCode;

    @TableField("supplier_item_name")
    private String supplierItemName;

    @TableField("quoted_price")
    private BigDecimal quotedPrice;

    /** 1 供应商单位 = N 物品单位，必须 > 0（C3/SV-E04） */
    @TableField("item_qty_per_supplier_unit")
    private BigDecimal itemQtyPerSupplierUnit;

    @TableField("supplier_unit_code")
    private String supplierUnitCode;

    @TableField("contract_price")
    private BigDecimal contractPrice;

    @TableField("tax_rate")
    private BigDecimal taxRate;

    /** CONTRACT/QUOTE/HISTORY */
    @TableField("price_type")
    private String priceType;

    /** 报价转关联的来源报价ID（02.1.2 §5） */
    @TableField("source_quotation_id")
    private Long sourceQuotationId;

    @TableField("is_default")
    private Integer isDefault;

    @TableField("terminated_at")
    private LocalDateTime terminatedAt;

    @TableField("terminate_reason")
    private String terminateReason;

    @TableField("remark")
    private String remark;

    @TableField("currency_code")
    private String currencyCode;

    @TableField("lead_time_days")
    private Integer leadTimeDays;

    @TableField("is_preferred")
    private Integer isPreferred;

    /** PENDING/ACTIVE/SUSPENDED/TERMINATED */
    @TableField("status")
    private String status;

    @TableField("effective_from")
    private LocalDate effectiveFrom;

    @TableField("effective_to")
    private LocalDate effectiveTo;

    @TableField("created_by")
    private Long createdBy;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_by")
    private Long updatedBy;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getItemId() { return itemId; }
    public void setItemId(Long itemId) { this.itemId = itemId; }
    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
    public String getSupplierItemCode() { return supplierItemCode; }
    public void setSupplierItemCode(String supplierItemCode) { this.supplierItemCode = supplierItemCode; }
    public String getSupplierItemName() { return supplierItemName; }
    public void setSupplierItemName(String supplierItemName) { this.supplierItemName = supplierItemName; }
    public BigDecimal getQuotedPrice() { return quotedPrice; }
    public void setQuotedPrice(BigDecimal quotedPrice) { this.quotedPrice = quotedPrice; }
    public BigDecimal getItemQtyPerSupplierUnit() { return itemQtyPerSupplierUnit; }
    public void setItemQtyPerSupplierUnit(BigDecimal itemQtyPerSupplierUnit) { this.itemQtyPerSupplierUnit = itemQtyPerSupplierUnit; }
    public String getSupplierUnitCode() { return supplierUnitCode; }
    public void setSupplierUnitCode(String supplierUnitCode) { this.supplierUnitCode = supplierUnitCode; }
    public BigDecimal getContractPrice() { return contractPrice; }
    public void setContractPrice(BigDecimal contractPrice) { this.contractPrice = contractPrice; }
    public BigDecimal getTaxRate() { return taxRate; }
    public void setTaxRate(BigDecimal taxRate) { this.taxRate = taxRate; }
    public String getPriceType() { return priceType; }
    public void setPriceType(String priceType) { this.priceType = priceType; }
    public Long getSourceQuotationId() { return sourceQuotationId; }
    public void setSourceQuotationId(Long sourceQuotationId) { this.sourceQuotationId = sourceQuotationId; }
    public Integer getIsDefault() { return isDefault; }
    public void setIsDefault(Integer isDefault) { this.isDefault = isDefault; }
    public LocalDateTime getTerminatedAt() { return terminatedAt; }
    public void setTerminatedAt(LocalDateTime terminatedAt) { this.terminatedAt = terminatedAt; }
    public String getTerminateReason() { return terminateReason; }
    public void setTerminateReason(String terminateReason) { this.terminateReason = terminateReason; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public Integer getLeadTimeDays() { return leadTimeDays; }
    public void setLeadTimeDays(Integer leadTimeDays) { this.leadTimeDays = leadTimeDays; }
    public Integer getIsPreferred() { return isPreferred; }
    public void setIsPreferred(Integer isPreferred) { this.isPreferred = isPreferred; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDate getEffectiveFrom() { return effectiveFrom; }
    public void setEffectiveFrom(LocalDate effectiveFrom) { this.effectiveFrom = effectiveFrom; }
    public LocalDate getEffectiveTo() { return effectiveTo; }
    public void setEffectiveTo(LocalDate effectiveTo) { this.effectiveTo = effectiveTo; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public Long getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(Long updatedBy) { this.updatedBy = updatedBy; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
