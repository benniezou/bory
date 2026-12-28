
package com.bory.weaver.pojo.crm.params.order.vo;

import java.io.Serializable;
import java.util.List;

public class PaymentEntity
implements Serializable {
    private String id;
    private String paymentEntityType;
    private String entityId;
    private String stageId;
    private String plannedMoney;
    private String plannedTime;
    private String chargebackMoney;
    private String chargebackTime;
    private List<ChargebackItem> chargebackItems;
    private String paidMoney;
    private String paidTime;
    private String invoiceMoney;
    private String invoiceTime;
    private InvoiceType invoiceType;
    private String invoiceNumber;
    private String taxNumber;
    private String content;
    private String deductionMoney;
    private String deductionTime;
    private DeductionItem deductionItem;
    private String prepaidMoney;
    private String prepaidTime;
    private PrepaidAccount prepaidAccount;
    private PrepaidMethod prepaidMethod;
    private String description;
    private String exchangeRate;
    private OrderUnit defaultUnit;

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getPaymentEntityType() {
        return this.paymentEntityType;
    }

    public void setPaymentEntityType(String paymentEntityType) {
        this.paymentEntityType = paymentEntityType;
    }

    public String getEntityId() {
        return this.entityId;
    }

    public void setEntityId(String entityId) {
        this.entityId = entityId;
    }

    public String getStageId() {
        return this.stageId;
    }

    public void setStageId(String stageId) {
        this.stageId = stageId;
    }

    public String getPlannedMoney() {
        return this.plannedMoney;
    }

    public void setPlannedMoney(String plannedMoney) {
        this.plannedMoney = plannedMoney;
    }

    public String getPlannedTime() {
        return this.plannedTime;
    }

    public void setPlannedTime(String plannedTime) {
        this.plannedTime = plannedTime;
    }

    public String getChargebackMoney() {
        return this.chargebackMoney;
    }

    public void setChargebackMoney(String chargebackMoney) {
        this.chargebackMoney = chargebackMoney;
    }

    public String getChargebackTime() {
        return this.chargebackTime;
    }

    public void setChargebackTime(String chargebackTime) {
        this.chargebackTime = chargebackTime;
    }

    public List<ChargebackItem> getChargebackItems() {
        return this.chargebackItems;
    }

    public void setChargebackItems(List<ChargebackItem> chargebackItems) {
        this.chargebackItems = chargebackItems;
    }

    public String getPaidMoney() {
        return this.paidMoney;
    }

    public void setPaidMoney(String paidMoney) {
        this.paidMoney = paidMoney;
    }

    public String getPaidTime() {
        return this.paidTime;
    }

    public void setPaidTime(String paidTime) {
        this.paidTime = paidTime;
    }

    public String getInvoiceMoney() {
        return this.invoiceMoney;
    }

    public void setInvoiceMoney(String invoiceMoney) {
        this.invoiceMoney = invoiceMoney;
    }

    public String getInvoiceTime() {
        return this.invoiceTime;
    }

    public void setInvoiceTime(String invoiceTime) {
        this.invoiceTime = invoiceTime;
    }

    public InvoiceType getInvoiceType() {
        return this.invoiceType;
    }

    public void setInvoiceType(InvoiceType invoiceType) {
        this.invoiceType = invoiceType;
    }

    public String getInvoiceNumber() {
        return this.invoiceNumber;
    }

    public void setInvoiceNumber(String invoiceNumber) {
        this.invoiceNumber = invoiceNumber;
    }

    public String getTaxNumber() {
        return this.taxNumber;
    }

    public void setTaxNumber(String taxNumber) {
        this.taxNumber = taxNumber;
    }

    public String getContent() {
        return this.content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getDeductionMoney() {
        return this.deductionMoney;
    }

    public void setDeductionMoney(String deductionMoney) {
        this.deductionMoney = deductionMoney;
    }

    public String getDeductionTime() {
        return this.deductionTime;
    }

    public void setDeductionTime(String deductionTime) {
        this.deductionTime = deductionTime;
    }

    public DeductionItem getDeductionItem() {
        return this.deductionItem;
    }

    public void setDeductionItem(DeductionItem deductionItem) {
        this.deductionItem = deductionItem;
    }

    public String getPrepaidMoney() {
        return this.prepaidMoney;
    }

    public void setPrepaidMoney(String prepaidMoney) {
        this.prepaidMoney = prepaidMoney;
    }

    public String getPrepaidTime() {
        return this.prepaidTime;
    }

    public void setPrepaidTime(String prepaidTime) {
        this.prepaidTime = prepaidTime;
    }

    public PrepaidAccount getPrepaidAccount() {
        return this.prepaidAccount;
    }

    public void setPrepaidAccount(PrepaidAccount prepaidAccount) {
        this.prepaidAccount = prepaidAccount;
    }

    public PrepaidMethod getPrepaidMethod() {
        return this.prepaidMethod;
    }

    public void setPrepaidMethod(PrepaidMethod prepaidMethod) {
        this.prepaidMethod = prepaidMethod;
    }

    public String getDescription() {
        return this.description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getExchangeRate() {
        return this.exchangeRate;
    }

    public void setExchangeRate(String exchangeRate) {
        this.exchangeRate = exchangeRate;
    }

    public OrderUnit getDefaultUnit() {
        return this.defaultUnit;
    }

    public void setDefaultUnit(OrderUnit defaultUnit) {
        this.defaultUnit = defaultUnit;
    }
}

