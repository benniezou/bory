package com.bory.gad.purchase.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 行政物品报价历史（表 gad_item_quotation，GAD-02.1.2 §5）。
 *
 * <p>每次报价独立记录、不覆盖（Q1/G4）；报价不等于成交价（Q2）；
 * 报价须带有效期，过期不参与比价（Q3）。作废 = 原记录 is_void=1 + 原因（不删除）；
 * 更正 = 新增记录写 corrected_from_id、原记录 is_corrected=1（更正链仅一层，Q5/Q6）。
 */
@TableName("gad_item_quotation")
public class ItemQuotation implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    /** 报价编号：业务侧录入（GAD-QT 流水规则未播种，见交付报告） */
    @TableField("quotation_no")
    private String quotationNo;

    @TableField("item_id")
    private Long itemId;

    @TableField("item_code_snapshot")
    private String itemCodeSnapshot;

    @TableField("supplier_id")
    private Long supplierId;

    @TableField("supplier_name_snapshot")
    private String supplierNameSnapshot;

    @TableField("unit_code")
    private String unitCode;

    @TableField("quoted_price")
    private BigDecimal quotedPrice;

    @TableField("currency_code")
    private String currencyCode;

    @TableField("min_order_qty")
    private BigDecimal minOrderQty;

    @TableField("tax_rate")
    private BigDecimal taxRate;

    @TableField("lead_time_days")
    private Integer leadTimeDays;

    @TableField("valid_from")
    private LocalDate validFrom;

    @TableField("valid_to")
    private LocalDate validTo;

    /** MANUAL/HISTORY/IMPORT/QUOTE_DOC */
    @TableField("source_type")
    private String sourceType;

    /** 是否已确认（0 未确认 / 1 已确认）；确认动作写 gad_review_record（02.1.2 Q4） */
    @TableField("is_confirmed")
    private Integer isConfirmed;

    /** 是否作废（0 否 / 1 是）；作废=原记录打标 + 原因，不删除、不新增（§5.2） */
    @TableField("is_void")
    private Integer isVoid;

    @TableField("void_reason")
    private String voidReason;

    /** 是否已被更正（0 否 / 1 是）；更正链仅一层，已更正记录不得再更正（Q5/Q6） */
    @TableField("is_corrected")
    private Integer isCorrected;

    /** 更正来源报价 ID（新更正记录指向原报价；原记录 is_corrected=1） */
    @TableField("corrected_from_id")
    private Long correctedFromId;

    @TableField("correct_reason")
    private String correctReason;

    @TableField("attachment_refs")
    private String attachmentRefs;

    @TableField("remark")
    private String remark;

    @Version
    @TableField("version_no")
    private Integer versionNo;

    @TableField("created_by")
    private Long createdBy;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_by")
    private Long updatedBy;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    @TableLogic(value = "0", delval = "2")
    @TableField("del_flag")
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getQuotationNo() { return quotationNo; }
    public void setQuotationNo(String quotationNo) { this.quotationNo = quotationNo; }
    public Long getItemId() { return itemId; }
    public void setItemId(Long itemId) { this.itemId = itemId; }
    public String getItemCodeSnapshot() { return itemCodeSnapshot; }
    public void setItemCodeSnapshot(String itemCodeSnapshot) { this.itemCodeSnapshot = itemCodeSnapshot; }
    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
    public String getSupplierNameSnapshot() { return supplierNameSnapshot; }
    public void setSupplierNameSnapshot(String supplierNameSnapshot) { this.supplierNameSnapshot = supplierNameSnapshot; }
    public String getUnitCode() { return unitCode; }
    public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
    public BigDecimal getQuotedPrice() { return quotedPrice; }
    public void setQuotedPrice(BigDecimal quotedPrice) { this.quotedPrice = quotedPrice; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public BigDecimal getMinOrderQty() { return minOrderQty; }
    public void setMinOrderQty(BigDecimal minOrderQty) { this.minOrderQty = minOrderQty; }
    public BigDecimal getTaxRate() { return taxRate; }
    public void setTaxRate(BigDecimal taxRate) { this.taxRate = taxRate; }
    public Integer getLeadTimeDays() { return leadTimeDays; }
    public void setLeadTimeDays(Integer leadTimeDays) { this.leadTimeDays = leadTimeDays; }
    public LocalDate getValidFrom() { return validFrom; }
    public void setValidFrom(LocalDate validFrom) { this.validFrom = validFrom; }
    public LocalDate getValidTo() { return validTo; }
    public void setValidTo(LocalDate validTo) { this.validTo = validTo; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public Integer getIsConfirmed() { return isConfirmed; }
    public void setIsConfirmed(Integer isConfirmed) { this.isConfirmed = isConfirmed; }
    public Integer getIsVoid() { return isVoid; }
    public void setIsVoid(Integer isVoid) { this.isVoid = isVoid; }
    public String getVoidReason() { return voidReason; }
    public void setVoidReason(String voidReason) { this.voidReason = voidReason; }
    public Integer getIsCorrected() { return isCorrected; }
    public void setIsCorrected(Integer isCorrected) { this.isCorrected = isCorrected; }
    public Long getCorrectedFromId() { return correctedFromId; }
    public void setCorrectedFromId(Long correctedFromId) { this.correctedFromId = correctedFromId; }
    public String getCorrectReason() { return correctReason; }
    public void setCorrectReason(String correctReason) { this.correctReason = correctReason; }
    public String getAttachmentRefs() { return attachmentRefs; }
    public void setAttachmentRefs(String attachmentRefs) { this.attachmentRefs = attachmentRefs; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Integer getVersionNo() { return versionNo; }
    public void setVersionNo(Integer versionNo) { this.versionNo = versionNo; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public Long getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(Long updatedBy) { this.updatedBy = updatedBy; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
