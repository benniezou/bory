package com.bory.customer.contract.domain.vo;

import java.math.BigDecimal;

import com.bory.common.annotation.Excel;

/**
 * 客户合约 Excel 导入对象（单 Sheet 平铺：表头字段 + 明细行）
 * <p>
 * 一份 Excel 导入一张合约：合约头字段按「首行填写、后续行可留空继承」解析，
 * 后续行若填写了与首行不一致的值，按该行报错。物料只认「物料料号」，
 * 物料名称仅作核对参考，服务端按料号反查物料主档并回填内部 ID。
 * </p>
 *
 * @author bory
 * @date 2026-12-04
 */
public class CustomerContractImportVO
{
    @Excel(name = "客户编码", sort = 1, width = 20, prompt = "必填，按客户编码匹配客户主档")
    private String customerCode;

    @Excel(name = "客户名称", sort = 2, width = 28, prompt = "仅核对参考，以客户编码为准")
    private String customerName;

    @Excel(name = "合同编号", sort = 3, width = 20, prompt = "可选，同一客户有效记录唯一")
    private String contractNo;

    @Excel(name = "签约销售员", sort = 4, width = 16, prompt = "必填")
    private String salespersonName;

    @Excel(name = "签约日期", sort = 5, width = 14, dateFormat = "yyyy-MM-dd", prompt = "yyyy-MM-dd，留空取当天")
    private String signDate;

    @Excel(name = "生效开始", sort = 6, width = 14, dateFormat = "yyyy-MM-dd", prompt = "必填，yyyy-MM-dd")
    private String validFrom;

    @Excel(name = "生效截止", sort = 7, width = 14, dateFormat = "yyyy-MM-dd", prompt = "必填，yyyy-MM-dd")
    private String validTo;

    @Excel(name = "结算币种", sort = 8, width = 10, prompt = "留空取客户默认币种")
    private String currency;

    @Excel(name = "付款条件", sort = 9, width = 20, prompt = "留空取客户默认付款条件")
    private String paymentTerm;

    @Excel(name = "交货条款", sort = 10, width = 20)
    private String deliveryTerm;

    @Excel(name = "合同税率(%)", sort = 11, width = 12, prompt = "如 13，留空取客户默认税率")
    private BigDecimal taxRate;

    @Excel(name = "物料料号", sort = 12, width = 20, prompt = "必填，按料号匹配启用状态的物料；同一份合约内不允许重复")
    private String materialCode;

    @Excel(name = "物料名称", sort = 13, width = 28, prompt = "仅核对参考，以物料料号为准")
    private String materialName;

    @Excel(name = "合约数量", sort = 14, width = 14, prompt = "必填，大于 0")
    private BigDecimal contractQty;

    @Excel(name = "合约单价", sort = 15, width = 14, prompt = "必填，不能为负数")
    private BigDecimal contractPrice;

    @Excel(name = "是否含税", sort = 16, width = 12, readConverterExp = "0=未税,1=含税", prompt = "0未税 / 1含税，留空默认未税")
    private String isTaxIncluded;

    @Excel(name = "是否禁止导入", sort = 17, width = 14, readConverterExp = "0=允许,1=禁止", prompt = "1 表示该料号禁止通过销售订单导入下单")
    private String importForbidden;

    @Excel(name = "备注", sort = 18, width = 30)
    private String remark;

    public String getCustomerCode() { return customerCode; }
    public void setCustomerCode(String customerCode) { this.customerCode = customerCode; }

    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }

    public String getContractNo() { return contractNo; }
    public void setContractNo(String contractNo) { this.contractNo = contractNo; }

    public String getSalespersonName() { return salespersonName; }
    public void setSalespersonName(String salespersonName) { this.salespersonName = salespersonName; }

    public String getSignDate() { return signDate; }
    public void setSignDate(String signDate) { this.signDate = signDate; }

    public String getValidFrom() { return validFrom; }
    public void setValidFrom(String validFrom) { this.validFrom = validFrom; }

    public String getValidTo() { return validTo; }
    public void setValidTo(String validTo) { this.validTo = validTo; }

    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }

    public String getPaymentTerm() { return paymentTerm; }
    public void setPaymentTerm(String paymentTerm) { this.paymentTerm = paymentTerm; }

    public String getDeliveryTerm() { return deliveryTerm; }
    public void setDeliveryTerm(String deliveryTerm) { this.deliveryTerm = deliveryTerm; }

    public BigDecimal getTaxRate() { return taxRate; }
    public void setTaxRate(BigDecimal taxRate) { this.taxRate = taxRate; }

    public String getMaterialCode() { return materialCode; }
    public void setMaterialCode(String materialCode) { this.materialCode = materialCode; }

    public String getMaterialName() { return materialName; }
    public void setMaterialName(String materialName) { this.materialName = materialName; }

    public BigDecimal getContractQty() { return contractQty; }
    public void setContractQty(BigDecimal contractQty) { this.contractQty = contractQty; }

    public BigDecimal getContractPrice() { return contractPrice; }
    public void setContractPrice(BigDecimal contractPrice) { this.contractPrice = contractPrice; }

    public String getIsTaxIncluded() { return isTaxIncluded; }
    public void setIsTaxIncluded(String isTaxIncluded) { this.isTaxIncluded = isTaxIncluded; }

    public String getImportForbidden() { return importForbidden; }
    public void setImportForbidden(String importForbidden) { this.importForbidden = importForbidden; }

    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
