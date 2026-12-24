package com.bory.crm.contract.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.common.domain.CrmAuditEntity;

/**
 * CRM-04 合同变更明细（crm_contract_change_item）。
 */
@TableName("crm_contract_change_item")
public class CrmContractChangeItem extends CrmAuditEntity
{
    private static final long serialVersionUID = 1L;

    @TableField("change_id")
    private Long changeId;

    @TableField(value = "contract_item_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long contractItemId;

    @TableField(value = "change_action", updateStrategy = FieldStrategy.ALWAYS)
    private String changeAction;

    @TableField(value = "line_no", updateStrategy = FieldStrategy.ALWAYS)
    private Integer lineNo;

    @TableField(value = "old_product_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long oldProductId;
    @TableField(value = "new_product_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long newProductId;

    @TableField(value = "old_product_code", updateStrategy = FieldStrategy.ALWAYS)
    private String oldProductCode;
    @TableField(value = "new_product_code", updateStrategy = FieldStrategy.ALWAYS)
    private String newProductCode;

    @TableField(value = "old_product_name", updateStrategy = FieldStrategy.ALWAYS)
    private String oldProductName;
    @TableField(value = "new_product_name", updateStrategy = FieldStrategy.ALWAYS)
    private String newProductName;

    @TableField(value = "old_specification", updateStrategy = FieldStrategy.ALWAYS)
    private String oldSpecification;
    @TableField(value = "new_specification", updateStrategy = FieldStrategy.ALWAYS)
    private String newSpecification;

    @TableField(value = "old_unit_code", updateStrategy = FieldStrategy.ALWAYS)
    private String oldUnitCode;
    @TableField(value = "new_unit_code", updateStrategy = FieldStrategy.ALWAYS)
    private String newUnitCode;

    @TableField(value = "old_quantity", updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal oldQuantity;
    @TableField(value = "new_quantity", updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal newQuantity;

    @TableField(value = "old_unit_price", updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal oldUnitPrice;
    @TableField(value = "new_unit_price", updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal newUnitPrice;

    @TableField(value = "old_discount_rate", updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal oldDiscountRate;
    @TableField(value = "new_discount_rate", updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal newDiscountRate;

    @TableField(value = "old_discount_amount", updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal oldDiscountAmount;
    @TableField(value = "new_discount_amount", updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal newDiscountAmount;

    @TableField(value = "old_tax_rate", updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal oldTaxRate;
    @TableField(value = "new_tax_rate", updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal newTaxRate;

    @TableField(value = "old_untaxed_amount", updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal oldUntaxedAmount;
    @TableField(value = "new_untaxed_amount", updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal newUntaxedAmount;

    @TableField(value = "old_tax_amount", updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal oldTaxAmount;
    @TableField(value = "new_tax_amount", updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal newTaxAmount;

    @TableField(value = "old_total_amount", updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal oldTotalAmount;
    @TableField(value = "new_total_amount", updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal newTotalAmount;

    @JsonFormat(pattern = "yyyy-MM-dd")
    @TableField(value = "old_delivery_date", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate oldDeliveryDate;
    @JsonFormat(pattern = "yyyy-MM-dd")
    @TableField(value = "new_delivery_date", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate newDeliveryDate;

    @TableField(value = "remarks", updateStrategy = FieldStrategy.ALWAYS)
    private String remarks;

    public Long getChangeId() { return changeId; }
    public void setChangeId(Long changeId) { this.changeId = changeId; }
    public Long getContractItemId() { return contractItemId; }
    public void setContractItemId(Long contractItemId) { this.contractItemId = contractItemId; }
    public String getChangeAction() { return changeAction; }
    public void setChangeAction(String changeAction) { this.changeAction = changeAction; }
    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }
    public Long getOldProductId() { return oldProductId; }
    public void setOldProductId(Long oldProductId) { this.oldProductId = oldProductId; }
    public Long getNewProductId() { return newProductId; }
    public void setNewProductId(Long newProductId) { this.newProductId = newProductId; }
    public String getOldProductCode() { return oldProductCode; }
    public void setOldProductCode(String oldProductCode) { this.oldProductCode = oldProductCode; }
    public String getNewProductCode() { return newProductCode; }
    public void setNewProductCode(String newProductCode) { this.newProductCode = newProductCode; }
    public String getOldProductName() { return oldProductName; }
    public void setOldProductName(String oldProductName) { this.oldProductName = oldProductName; }
    public String getNewProductName() { return newProductName; }
    public void setNewProductName(String newProductName) { this.newProductName = newProductName; }
    public String getOldSpecification() { return oldSpecification; }
    public void setOldSpecification(String oldSpecification) { this.oldSpecification = oldSpecification; }
    public String getNewSpecification() { return newSpecification; }
    public void setNewSpecification(String newSpecification) { this.newSpecification = newSpecification; }
    public String getOldUnitCode() { return oldUnitCode; }
    public void setOldUnitCode(String oldUnitCode) { this.oldUnitCode = oldUnitCode; }
    public String getNewUnitCode() { return newUnitCode; }
    public void setNewUnitCode(String newUnitCode) { this.newUnitCode = newUnitCode; }
    public BigDecimal getOldQuantity() { return oldQuantity; }
    public void setOldQuantity(BigDecimal oldQuantity) { this.oldQuantity = oldQuantity; }
    public BigDecimal getNewQuantity() { return newQuantity; }
    public void setNewQuantity(BigDecimal newQuantity) { this.newQuantity = newQuantity; }
    public BigDecimal getOldUnitPrice() { return oldUnitPrice; }
    public void setOldUnitPrice(BigDecimal oldUnitPrice) { this.oldUnitPrice = oldUnitPrice; }
    public BigDecimal getNewUnitPrice() { return newUnitPrice; }
    public void setNewUnitPrice(BigDecimal newUnitPrice) { this.newUnitPrice = newUnitPrice; }
    public BigDecimal getOldDiscountRate() { return oldDiscountRate; }
    public void setOldDiscountRate(BigDecimal oldDiscountRate) { this.oldDiscountRate = oldDiscountRate; }
    public BigDecimal getNewDiscountRate() { return newDiscountRate; }
    public void setNewDiscountRate(BigDecimal newDiscountRate) { this.newDiscountRate = newDiscountRate; }
    public BigDecimal getOldDiscountAmount() { return oldDiscountAmount; }
    public void setOldDiscountAmount(BigDecimal oldDiscountAmount) { this.oldDiscountAmount = oldDiscountAmount; }
    public BigDecimal getNewDiscountAmount() { return newDiscountAmount; }
    public void setNewDiscountAmount(BigDecimal newDiscountAmount) { this.newDiscountAmount = newDiscountAmount; }
    public BigDecimal getOldTaxRate() { return oldTaxRate; }
    public void setOldTaxRate(BigDecimal oldTaxRate) { this.oldTaxRate = oldTaxRate; }
    public BigDecimal getNewTaxRate() { return newTaxRate; }
    public void setNewTaxRate(BigDecimal newTaxRate) { this.newTaxRate = newTaxRate; }
    public BigDecimal getOldUntaxedAmount() { return oldUntaxedAmount; }
    public void setOldUntaxedAmount(BigDecimal oldUntaxedAmount) { this.oldUntaxedAmount = oldUntaxedAmount; }
    public BigDecimal getNewUntaxedAmount() { return newUntaxedAmount; }
    public void setNewUntaxedAmount(BigDecimal newUntaxedAmount) { this.newUntaxedAmount = newUntaxedAmount; }
    public BigDecimal getOldTaxAmount() { return oldTaxAmount; }
    public void setOldTaxAmount(BigDecimal oldTaxAmount) { this.oldTaxAmount = oldTaxAmount; }
    public BigDecimal getNewTaxAmount() { return newTaxAmount; }
    public void setNewTaxAmount(BigDecimal newTaxAmount) { this.newTaxAmount = newTaxAmount; }
    public BigDecimal getOldTotalAmount() { return oldTotalAmount; }
    public void setOldTotalAmount(BigDecimal oldTotalAmount) { this.oldTotalAmount = oldTotalAmount; }
    public BigDecimal getNewTotalAmount() { return newTotalAmount; }
    public void setNewTotalAmount(BigDecimal newTotalAmount) { this.newTotalAmount = newTotalAmount; }
    public LocalDate getOldDeliveryDate() { return oldDeliveryDate; }
    public void setOldDeliveryDate(LocalDate oldDeliveryDate) { this.oldDeliveryDate = oldDeliveryDate; }
    public LocalDate getNewDeliveryDate() { return newDeliveryDate; }
    public void setNewDeliveryDate(LocalDate newDeliveryDate) { this.newDeliveryDate = newDeliveryDate; }
    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }
}
