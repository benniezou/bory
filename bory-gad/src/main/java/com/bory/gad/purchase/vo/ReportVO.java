package com.bory.gad.purchase.vo;

import com.bory.common.annotation.Excel;

import java.util.List;
import java.util.Map;

/**
 * 报表出参（GAD-02.1.9）。
 *
 * <p>每份报表都带数据状态标注（REALTIME / SNAPSHOT / PROVISIONAL）与取数时间，
 * 未结账期间出实时数、已结账期间出快照数——口径不清的报表在财务上没有意义。
 * 行按币种分组返回，不提供跨币种合计列。
 */
public class ReportVO {

    private String reportCode;

    private String reportName;

    private String companyId;

    private String startPeriod;

    private String endPeriod;

    /** REALTIME / SNAPSHOT / PROVISIONAL。 */
    private String dataBasis;

    private String dataAsOf;

    /** 区间内已结账期间。 */
    private List<String> closedPeriods;

    /** 列定义：key + 中文名，前端按序渲染表头。 */
    private List<Column> columns;

    /** 数据行：值统一字符串（金额为 null 时不填 0）。 */
    private List<Map<String, Object>> rows;

    /** 导出行数上限保护：超限时 true，提示收窄条件。 */
    private Boolean truncated;

    private Long totalRows;

    public String getReportCode() { return reportCode; }
    public void setReportCode(String reportCode) { this.reportCode = reportCode; }
    public String getReportName() { return reportName; }
    public void setReportName(String reportName) { this.reportName = reportName; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getStartPeriod() { return startPeriod; }
    public void setStartPeriod(String startPeriod) { this.startPeriod = startPeriod; }
    public String getEndPeriod() { return endPeriod; }
    public void setEndPeriod(String endPeriod) { this.endPeriod = endPeriod; }
    public String getDataBasis() { return dataBasis; }
    public void setDataBasis(String dataBasis) { this.dataBasis = dataBasis; }
    public String getDataAsOf() { return dataAsOf; }
    public void setDataAsOf(String dataAsOf) { this.dataAsOf = dataAsOf; }
    public List<String> getClosedPeriods() { return closedPeriods; }
    public void setClosedPeriods(List<String> closedPeriods) { this.closedPeriods = closedPeriods; }
    public List<Column> getColumns() { return columns; }
    public void setColumns(List<Column> columns) { this.columns = columns; }
    public List<Map<String, Object>> getRows() { return rows; }
    public void setRows(List<Map<String, Object>> rows) { this.rows = rows; }
    public Boolean getTruncated() { return truncated; }
    public void setTruncated(Boolean truncated) { this.truncated = truncated; }
    public Long getTotalRows() { return totalRows; }
    public void setTotalRows(Long totalRows) { this.totalRows = totalRows; }

    /** 列元数据。 */
    public static class Column {

        private String key;

        private String title;

        /** AMOUNT / TEXT / CODE / COUNT / DATE。 */
        private String type;

        public Column() {
        }

        public Column(String key, String title, String type) {
            this.key = key;
            this.title = title;
            this.type = type;
        }

        public String getKey() { return key; }
        public void setKey(String key) { this.key = key; }
        public String getTitle() { return title; }
        public void setTitle(String title) { this.title = title; }
        public String getType() { return type; }
        public void setType(String type) { this.type = type; }
    }

    /**
     * Excel 导出行：列固定为「维度 + 币种 + 四类金额」，
     * 报表列虽各有差异，但导出必须带币种，避免使用者自行相加不同币种。
     */
    public static class ReportRow {

        @Excel(name = "期间", sort = 1, width = 12)
        private String periodKey;

        @Excel(name = "维度", sort = 2, width = 28)
        private String dimensionName;

        @Excel(name = "维度编码", sort = 3, width = 20)
        private String dimensionCode;

        @Excel(name = "币种", sort = 4, width = 10)
        private String currencyCode;

        @Excel(name = "采购发生额", sort = 5, width = 16)
        private String procurementAmount;

        @Excel(name = "验收金额", sort = 6, width = 16)
        private String acceptanceAmount;

        @Excel(name = "发票金额", sort = 7, width = 16)
        private String invoiceAmount;

        @Excel(name = "付款金额", sort = 8, width = 16)
        private String paymentAmount;

        @Excel(name = "差异金额", sort = 9, width = 16)
        private String diffAmount;

        @Excel(name = "数量", sort = 10, width = 12)
        private String quantity;

        @Excel(name = "笔数", sort = 11, width = 10, cellType = Excel.ColumnType.NUMERIC)
        private Long rowCount;

        @Excel(name = "备注", sort = 12, width = 30)
        private String note;

        public String getPeriodKey() { return periodKey; }
        public void setPeriodKey(String periodKey) { this.periodKey = periodKey; }
        public String getDimensionName() { return dimensionName; }
        public void setDimensionName(String dimensionName) { this.dimensionName = dimensionName; }
        public String getDimensionCode() { return dimensionCode; }
        public void setDimensionCode(String dimensionCode) { this.dimensionCode = dimensionCode; }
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
        public String getDiffAmount() { return diffAmount; }
        public void setDiffAmount(String diffAmount) { this.diffAmount = diffAmount; }
        public String getQuantity() { return quantity; }
        public void setQuantity(String quantity) { this.quantity = quantity; }
        public Long getRowCount() { return rowCount; }
        public void setRowCount(Long rowCount) { this.rowCount = rowCount; }
        public String getNote() { return note; }
        public void setNote(String note) { this.note = note; }
    }
}
