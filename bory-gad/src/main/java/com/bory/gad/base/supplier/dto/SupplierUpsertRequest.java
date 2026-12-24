package com.bory.gad.base.supplier.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** 供应商主档新增/修改请求（编码由系统生成、状态经独立启停动作变更）。 */
public class SupplierUpsertRequest {

    private Long id;

    private String supplierName;

    private String shortName;

    private String supplierType;

    private String supplierLevel;

    private String creditCode;

    private String companyStatus;

    private LocalDate establishedDate;

    private BigDecimal registeredCapital;

    private String registeredCapitalCurrency;

    private String regAddress;

    private String officeAddress;

    private String website;

    private String zipCode;

    private String countryCode;

    private String taxpayerId;

    private String taxpayerType;

    private String settlementCurrency;

    private String paymentTerms;

    private String freightPay;

    private String transportMode;

    private String tradeTerms;

    private List<String> materialCategories;

    private String coreProductsDesc;

    private Integer deliveryLeadTime;

    private String remark;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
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
    public List<String> getMaterialCategories() { return materialCategories; }
    public void setMaterialCategories(List<String> materialCategories) { this.materialCategories = materialCategories; }
    public String getCoreProductsDesc() { return coreProductsDesc; }
    public void setCoreProductsDesc(String coreProductsDesc) { this.coreProductsDesc = coreProductsDesc; }
    public Integer getDeliveryLeadTime() { return deliveryLeadTime; }
    public void setDeliveryLeadTime(Integer deliveryLeadTime) { this.deliveryLeadTime = deliveryLeadTime; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
