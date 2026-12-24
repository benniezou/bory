package com.bory.gad.base.supplier.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import org.apache.ibatis.type.Alias;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * GAD 供应商主档（表 gad_supplier）。
 *
 * <p>独立于 ERP 供应商主数据：编码由 GAD_SUPPLIER 规则自动生成，状态 ACTIVE/DISABLED，逻辑删除 0/2。
 */
@Alias("GadSupplier")
@TableName("gad_supplier")
public class Supplier implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("supplier_code")
    private String supplierCode;

    @TableField("supplier_name")
    private String supplierName;

    @TableField("short_name")
    private String shortName;

    @TableField("supplier_type")
    private String supplierType;

    @TableField("supplier_level")
    private String supplierLevel;

    @TableField("credit_code")
    private String creditCode;

    @TableField("company_status")
    private String companyStatus;

    @TableField("established_date")
    private LocalDate establishedDate;

    @TableField("registered_capital")
    private BigDecimal registeredCapital;

    @TableField("registered_capital_currency")
    private String registeredCapitalCurrency;

    @TableField("reg_address")
    private String regAddress;

    @TableField("office_address")
    private String officeAddress;

    @TableField("website")
    private String website;

    @TableField("zip_code")
    private String zipCode;

    @TableField("country_code")
    private String countryCode;

    @TableField("taxpayer_id")
    private String taxpayerId;

    @TableField("taxpayer_type")
    private String taxpayerType;

    @TableField("settlement_currency")
    private String settlementCurrency;

    @TableField("payment_terms")
    private String paymentTerms;

    @TableField("freight_pay")
    private String freightPay;

    @TableField("transport_mode")
    private String transportMode;

    @TableField("trade_terms")
    private String tradeTerms;

    @TableField("material_categories")
    private String materialCategories;

    @TableField("core_products_desc")
    private String coreProductsDesc;

    @TableField("delivery_lead_time")
    private Integer deliveryLeadTime;

    @TableField("status")
    private String status;

    @TableField("remark")
    private String remark;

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
    public String getSupplierCode() { return supplierCode; }
    public void setSupplierCode(String supplierCode) { this.supplierCode = supplierCode; }
    public String getSupplierName() { return supplierName; }
    public void setSupplierName(String supplierName) { this.supplierName = supplierName; }
    public String getShortName() { return shortName; }
    public void setShortName(String shortName) { this.shortName = shortName; }
    public String getSupplierType() { return supplierType; }
    public void setSupplierType(String supplierType) { this.supplierType = supplierType; }
    public String getSupplierLevel() { return supplierLevel; }
    public void setSupplierLevel(String supplierLevel) { this.supplierLevel = supplierLevel; }
    public String getCreditCode() { return creditCode; }
    public void setCreditCode(String creditCode) { this.creditCode = creditCode; }
    public String getCompanyStatus() { return companyStatus; }
    public void setCompanyStatus(String companyStatus) { this.companyStatus = companyStatus; }
    public LocalDate getEstablishedDate() { return establishedDate; }
    public void setEstablishedDate(LocalDate establishedDate) { this.establishedDate = establishedDate; }
    public BigDecimal getRegisteredCapital() { return registeredCapital; }
    public void setRegisteredCapital(BigDecimal registeredCapital) { this.registeredCapital = registeredCapital; }
    public String getRegisteredCapitalCurrency() { return registeredCapitalCurrency; }
    public void setRegisteredCapitalCurrency(String registeredCapitalCurrency) { this.registeredCapitalCurrency = registeredCapitalCurrency; }
    public String getRegAddress() { return regAddress; }
    public void setRegAddress(String regAddress) { this.regAddress = regAddress; }
    public String getOfficeAddress() { return officeAddress; }
    public void setOfficeAddress(String officeAddress) { this.officeAddress = officeAddress; }
    public String getWebsite() { return website; }
    public void setWebsite(String website) { this.website = website; }
    public String getZipCode() { return zipCode; }
    public void setZipCode(String zipCode) { this.zipCode = zipCode; }
    public String getCountryCode() { return countryCode; }
    public void setCountryCode(String countryCode) { this.countryCode = countryCode; }
    public String getTaxpayerId() { return taxpayerId; }
    public void setTaxpayerId(String taxpayerId) { this.taxpayerId = taxpayerId; }
    public String getTaxpayerType() { return taxpayerType; }
    public void setTaxpayerType(String taxpayerType) { this.taxpayerType = taxpayerType; }
    public String getSettlementCurrency() { return settlementCurrency; }
    public void setSettlementCurrency(String settlementCurrency) { this.settlementCurrency = settlementCurrency; }
    public String getPaymentTerms() { return paymentTerms; }
    public void setPaymentTerms(String paymentTerms) { this.paymentTerms = paymentTerms; }
    public String getFreightPay() { return freightPay; }
    public void setFreightPay(String freightPay) { this.freightPay = freightPay; }
    public String getTransportMode() { return transportMode; }
    public void setTransportMode(String transportMode) { this.transportMode = transportMode; }
    public String getTradeTerms() { return tradeTerms; }
    public void setTradeTerms(String tradeTerms) { this.tradeTerms = tradeTerms; }
    public String getMaterialCategories() { return materialCategories; }
    public void setMaterialCategories(String materialCategories) { this.materialCategories = materialCategories; }
    public String getCoreProductsDesc() { return coreProductsDesc; }
    public void setCoreProductsDesc(String coreProductsDesc) { this.coreProductsDesc = coreProductsDesc; }
    public Integer getDeliveryLeadTime() { return deliveryLeadTime; }
    public void setDeliveryLeadTime(Integer deliveryLeadTime) { this.deliveryLeadTime = deliveryLeadTime; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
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
