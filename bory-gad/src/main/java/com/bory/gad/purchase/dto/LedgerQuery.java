package com.bory.gad.purchase.dto;

/**
 * 采购台账查询条件（视图 v_gad_purchase_ledger，只读）。
 *
 * <p>台账不提供写接口：行由「已确认 / 已冲销」的执行单投影而来（02.1.8 M1）。
 */
public class LedgerQuery {

    private Long companyId;

    /** 执行单号 / 供应商名 模糊。 */
    private String keyword;

    /** 单期间（yyyyMM）；与区间同时出现时以单期间为准。 */
    private String periodKey;

    private String startPeriod;

    private String endPeriod;

    private Long supplierId;

    private Long executorId;

    /** DIRECT / AGREEMENT / ORDER 等执行方式。 */
    private String executionType;

    private String currencyCode;

    /** 1 只看已确认未开票（对账推进用）。 */
    private Integer uninvoicedOnly;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public String getPeriodKey() { return periodKey; }
    public void setPeriodKey(String periodKey) { this.periodKey = periodKey; }
    public String getStartPeriod() { return startPeriod; }
    public void setStartPeriod(String startPeriod) { this.startPeriod = startPeriod; }
    public String getEndPeriod() { return endPeriod; }
    public void setEndPeriod(String endPeriod) { this.endPeriod = endPeriod; }
    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
    public Long getExecutorId() { return executorId; }
    public void setExecutorId(Long executorId) { this.executorId = executorId; }
    public String getExecutionType() { return executionType; }
    public void setExecutionType(String executionType) { this.executionType = executionType; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public Integer getUninvoicedOnly() { return uninvoicedOnly; }
    public void setUninvoicedOnly(Integer uninvoicedOnly) { this.uninvoicedOnly = uninvoicedOnly; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
