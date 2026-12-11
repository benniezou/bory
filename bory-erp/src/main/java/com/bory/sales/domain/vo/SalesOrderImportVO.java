package com.bory.sales.domain.vo;

import java.math.BigDecimal;

import com.bory.common.annotation.Excel;

/**
 * 销售订单 Excel 导入对象（单 Sheet 平铺：订单头字段 + 明细行）
 * <p>
 * 一份 Excel 导入一张订单：订单头字段按「首行填写、后续行可留空继承」解析，
 * 后续行填写了与首行不一致的值按该行报错。明细按「客户 + 物料料号」匹配
 * 客户有效合约明细：命中且禁止导入的料号直接拦截；未命中时按配置项
 * sales.import.contract.mode（STRICT/WARN/OFF）处理。
 * </p>
 *
 * @author bory
 * @date 2026-12-04
 */
public class SalesOrderImportVO
{
    @Excel(name = "客户编码", sort = 1, width = 20, prompt = "必填，按客户编码匹配客户主档")
    private String customerCode;

    @Excel(name = "客户名称", sort = 2, width = 28, prompt = "仅核对参考，以客户编码为准")
    private String customerName;

    @Excel(name = "发货仓库编码", sort = 3, width = 18, prompt = "必填，按地点编码匹配启用状态的仓库")
    private String warehouseCode;

    @Excel(name = "订单日期", sort = 4, width = 14, dateFormat = "yyyy-MM-dd", prompt = "yyyy-MM-dd，留空取当天")
    private String orderDate;

    @Excel(name = "要求交期", sort = 5, width = 14, dateFormat = "yyyy-MM-dd", prompt = "yyyy-MM-dd，留空取订单日期+7天")
    private String deliveryDate;

    @Excel(name = "币种", sort = 6, width = 10, prompt = "留空取客户默认币种")
    private String currency;

    @Excel(name = "税率(%)", sort = 7, width = 10, prompt = "如 13，留空取客户默认税率")
    private BigDecimal taxRate;

    @Excel(name = "付款条件", sort = 8, width = 14, prompt = "留空取客户默认付款条件")
    private String paymentTerm;

    @Excel(name = "销售员", sort = 9, width = 14)
    private String salesperson;

    @Excel(name = "收货人", sort = 10, width = 14, prompt = "留空取客户默认收货地址联系人")
    private String receiverName;

    @Excel(name = "收货电话", sort = 11, width = 16)
    private String receiverPhone;

    @Excel(name = "收货地址", sort = 12, width = 36, prompt = "留空取客户默认收货地址")
    private String shippingAddress;

    @Excel(name = "物料料号", sort = 13, width = 20, prompt = "必填，按料号匹配启用状态的物料")
    private String materialCode;

    @Excel(name = "物料名称", sort = 14, width = 28, prompt = "仅核对参考，以物料料号为准")
    private String materialName;

    @Excel(name = "数量", sort = 15, width = 14, prompt = "必填，大于 0")
    private BigDecimal orderQty;

    @Excel(name = "不含税单价", sort = 16, width = 14, prompt = "命中合约时留空取合约价；未命中合约时必填")
    private BigDecimal unitPriceExclTax;

    @Excel(name = "行交期", sort = 17, width = 14, dateFormat = "yyyy-MM-dd", prompt = "yyyy-MM-dd，留空取要求交期")
    private String lineDeliveryDate;

    @Excel(name = "备注", sort = 18, width = 30)
    private String remark;

    public String getCustomerCode() { return customerCode; }
    public void setCustomerCode(String customerCode) { this.customerCode = customerCode; }

    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }

    public String getWarehouseCode() { return warehouseCode; }
    public void setWarehouseCode(String warehouseCode) { this.warehouseCode = warehouseCode; }

    public String getOrderDate() { return orderDate; }
    public void setOrderDate(String orderDate) { this.orderDate = orderDate; }

    public String getDeliveryDate() { return deliveryDate; }
    public void setDeliveryDate(String deliveryDate) { this.deliveryDate = deliveryDate; }

    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }

    public BigDecimal getTaxRate() { return taxRate; }
    public void setTaxRate(BigDecimal taxRate) { this.taxRate = taxRate; }

    public String getPaymentTerm() { return paymentTerm; }
    public void setPaymentTerm(String paymentTerm) { this.paymentTerm = paymentTerm; }

    public String getSalesperson() { return salesperson; }
    public void setSalesperson(String salesperson) { this.salesperson = salesperson; }

    public String getReceiverName() { return receiverName; }
    public void setReceiverName(String receiverName) { this.receiverName = receiverName; }

    public String getReceiverPhone() { return receiverPhone; }
    public void setReceiverPhone(String receiverPhone) { this.receiverPhone = receiverPhone; }

    public String getShippingAddress() { return shippingAddress; }
    public void setShippingAddress(String shippingAddress) { this.shippingAddress = shippingAddress; }

    public String getMaterialCode() { return materialCode; }
    public void setMaterialCode(String materialCode) { this.materialCode = materialCode; }

    public String getMaterialName() { return materialName; }
    public void setMaterialName(String materialName) { this.materialName = materialName; }

    public BigDecimal getOrderQty() { return orderQty; }
    public void setOrderQty(BigDecimal orderQty) { this.orderQty = orderQty; }

    public BigDecimal getUnitPriceExclTax() { return unitPriceExclTax; }
    public void setUnitPriceExclTax(BigDecimal unitPriceExclTax) { this.unitPriceExclTax = unitPriceExclTax; }

    public String getLineDeliveryDate() { return lineDeliveryDate; }
    public void setLineDeliveryDate(String lineDeliveryDate) { this.lineDeliveryDate = lineDeliveryDate; }

    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
