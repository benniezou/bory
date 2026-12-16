package com.bory.gad.purchase.vo;

/**
 * 采购看板期间金额（按币种分组的一行）。
 *
 * <p>四类金额各自独立，跨币种永不相加；金额缺失保持 {@code null}，
 * 尤其财务付款缺失不能写成 0，否则台账会把「未付款」误读成「已付清」。
 */
public class SupplyDashboardAmountVO {

    private String currencyCode;

    /** 采购净额：Σ已确认执行金额（含冲销负数），不重复减退库。 */
    private String procurementAmount;

    private String acceptanceAmount;

    private String invoiceAmount;

    private String paymentAmount;

    /** 台账行数，用于金额覆盖率分母。 */
    private Long ledgerRows;

    private Long invoiceRows;

    private Long paymentRows;

    public String getCurrencyCode() {
        return currencyCode;
    }

    public void setCurrencyCode(String currencyCode) {
        this.currencyCode = currencyCode;
    }

    public String getProcurementAmount() {
        return procurementAmount;
    }

    public void setProcurementAmount(String procurementAmount) {
        this.procurementAmount = procurementAmount;
    }

    public String getAcceptanceAmount() {
        return acceptanceAmount;
    }

    public void setAcceptanceAmount(String acceptanceAmount) {
        this.acceptanceAmount = acceptanceAmount;
    }

    public String getInvoiceAmount() {
        return invoiceAmount;
    }

    public void setInvoiceAmount(String invoiceAmount) {
        this.invoiceAmount = invoiceAmount;
    }

    public String getPaymentAmount() {
        return paymentAmount;
    }

    public void setPaymentAmount(String paymentAmount) {
        this.paymentAmount = paymentAmount;
    }

    public Long getLedgerRows() {
        return ledgerRows;
    }

    public void setLedgerRows(Long ledgerRows) {
        this.ledgerRows = ledgerRows;
    }

    public Long getInvoiceRows() {
        return invoiceRows;
    }

    public void setInvoiceRows(Long invoiceRows) {
        this.invoiceRows = invoiceRows;
    }

    public Long getPaymentRows() {
        return paymentRows;
    }

    public void setPaymentRows(Long paymentRows) {
        this.paymentRows = paymentRows;
    }
}
