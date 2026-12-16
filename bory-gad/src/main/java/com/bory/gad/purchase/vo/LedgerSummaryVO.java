package com.bory.gad.purchase.vo;

import java.util.List;

/**
 * 台账汇总出参（按币种分行，不做跨币种合计）。
 *
 * <p>刻意不提供 grandTotal：不同币种相加在业务上无意义（02.1.9 §4.3），
 * 前端要「总量」只能按币种分列展示。
 */
public class LedgerSummaryVO {

    private String companyId;

    private String startPeriod;

    private String endPeriod;

    /** 每币种一行四类金额。 */
    private List<CurrencyAmount> byCurrency;

    /** 区间内已结账（预结 / 终结）期间，前端据此锁定编辑。 */
    private List<String> closedPeriods;

    /** 取数时间 yyyy-MM-dd HH:mm:ss。 */
    private String dataAsOf;

    /** 缺失口径提示，如 PAYMENT_NOT_SYNCED。 */
    private List<String> missingFlags;

    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getStartPeriod() { return startPeriod; }
    public void setStartPeriod(String startPeriod) { this.startPeriod = startPeriod; }
    public String getEndPeriod() { return endPeriod; }
    public void setEndPeriod(String endPeriod) { this.endPeriod = endPeriod; }
    public List<CurrencyAmount> getByCurrency() { return byCurrency; }
    public void setByCurrency(List<CurrencyAmount> byCurrency) { this.byCurrency = byCurrency; }
    public List<String> getClosedPeriods() { return closedPeriods; }
    public void setClosedPeriods(List<String> closedPeriods) { this.closedPeriods = closedPeriods; }
    public String getDataAsOf() { return dataAsOf; }
    public void setDataAsOf(String dataAsOf) { this.dataAsOf = dataAsOf; }
    public List<String> getMissingFlags() { return missingFlags; }
    public void setMissingFlags(List<String> missingFlags) { this.missingFlags = missingFlags; }

    /** 单币种汇总；金额缺失保持 null，不用 0 冒充。 */
    public static class CurrencyAmount {

        private String currencyCode;

        private String procurementAmount;

        private String acceptanceAmount;

        private String invoiceAmount;

        private String paymentAmount;

        /** 冲销（退货）金额绝对值，仅分析列，不参与净额（02.1.8 §6）。 */
        private String returnAmount;

        /** 未开票执行单笔数。 */
        private Long uninvoicedCount;

        private Long rowCount;

        public String getCurrencyCode() { return currencyCode; }
        public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
        public String getProcurementAmount() { return procurementAmount; }
        public void setProcurementAmount(String procurementAmount) { this.procurementAmount = procurementAmount; }
        public String getAcceptanceAmount() { return acceptanceAmount; }
        public void setAcceptanceAmount(String acceptanceAmount) { this.acceptanceAmount = acceptanceAmount; }
        public String getInvoiceAmount() { return invoiceAmount; }
        public void setInvoiceAmount(String invoiceAmount) { this.invoiceAmount = invoiceAmount; }
        public String getPaymentAmount() { return paymentAmount; }
        public void setPaymentAmount(String paymentAmount) { this.paymentAmount = paymentAmount; }
        public String getReturnAmount() { return returnAmount; }
        public void setReturnAmount(String returnAmount) { this.returnAmount = returnAmount; }
        public Long getUninvoicedCount() { return uninvoicedCount; }
        public void setUninvoicedCount(Long uninvoicedCount) { this.uninvoicedCount = uninvoicedCount; }
        public Long getRowCount() { return rowCount; }
        public void setRowCount(Long rowCount) { this.rowCount = rowCount; }
    }
}
