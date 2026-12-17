package com.bory.gad.canteen.meal.dto;

import java.math.BigDecimal;

/** 就餐记录菜品明细行请求（新增/修改/整体替换共用）。 */
public class CanteenMealRecordLineRequest {

    private Integer lineNo;

    private Long dishId;

    private String dishCodeSnapshot;

    private String dishNameSnapshot;

    private BigDecimal quantity;

    private BigDecimal unitPrice;

    private BigDecimal grossAmount;

    private BigDecimal subsidyAmount;

    private BigDecimal payableAmount;

    private String currencyCode;

    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }
    public Long getDishId() { return dishId; }
    public void setDishId(Long dishId) { this.dishId = dishId; }
    public String getDishCodeSnapshot() { return dishCodeSnapshot; }
    public void setDishCodeSnapshot(String dishCodeSnapshot) { this.dishCodeSnapshot = dishCodeSnapshot; }
    public String getDishNameSnapshot() { return dishNameSnapshot; }
    public void setDishNameSnapshot(String dishNameSnapshot) { this.dishNameSnapshot = dishNameSnapshot; }
    public BigDecimal getQuantity() { return quantity; }
    public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }
    public BigDecimal getGrossAmount() { return grossAmount; }
    public void setGrossAmount(BigDecimal grossAmount) { this.grossAmount = grossAmount; }
    public BigDecimal getSubsidyAmount() { return subsidyAmount; }
    public void setSubsidyAmount(BigDecimal subsidyAmount) { this.subsidyAmount = subsidyAmount; }
    public BigDecimal getPayableAmount() { return payableAmount; }
    public void setPayableAmount(BigDecimal payableAmount) { this.payableAmount = payableAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
}
