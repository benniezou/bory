package com.bory.gad.purchase.dto;

/**
 * 报表取数 / 导出条件（GAD-02.1.9）。
 *
 * <p>reportCode 固定 PR-01～PR-10，不在目录内的编号直接拒绝，不自造报表。
 * 下钻（drill）复用同一条件对象，但服务端会重跑权限与 company_id 收窄，不继承上游过滤结果。
 */
public class ReportQuery {

    private Long companyId;

    /** PR-01 ~ PR-10。 */
    private String reportCode;

    /** 单期间；区间类报表留空并用 startPeriod/endPeriod。 */
    private String periodKey;

    private String startPeriod;

    private String endPeriod;

    /** 币种：排名与合计只在同币种内比较。 */
    private String currencyCode;

    private Long supplierId;

    private Long categoryId;

    private Long executorId;

    /** 下钻定位：供应商排行下钻到明细时传供应商，明细下钻到执行单时传执行单。 */
    private Long drillSupplierId;

    private Long drillExecutionId;

    /** 排行取前 N，默认 20。 */
    private Integer topN;

    /** 1 包含零发生额行（默认剔除，避免长尾噪声）。 */
    private Integer includeZero;

    private long pageNum = 1L;

    private long pageSize = 200L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getReportCode() { return reportCode; }
    public void setReportCode(String reportCode) { this.reportCode = reportCode; }
    public String getPeriodKey() { return periodKey; }
    public void setPeriodKey(String periodKey) { this.periodKey = periodKey; }
    public String getStartPeriod() { return startPeriod; }
    public void setStartPeriod(String startPeriod) { this.startPeriod = startPeriod; }
    public String getEndPeriod() { return endPeriod; }
    public void setEndPeriod(String endPeriod) { this.endPeriod = endPeriod; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }
    public Long getExecutorId() { return executorId; }
    public void setExecutorId(Long executorId) { this.executorId = executorId; }
    public Long getDrillSupplierId() { return drillSupplierId; }
    public void setDrillSupplierId(Long drillSupplierId) { this.drillSupplierId = drillSupplierId; }
    public Long getDrillExecutionId() { return drillExecutionId; }
    public void setDrillExecutionId(Long drillExecutionId) { this.drillExecutionId = drillExecutionId; }
    public Integer getTopN() { return topN; }
    public void setTopN(Integer topN) { this.topN = topN; }
    public Integer getIncludeZero() { return includeZero; }
    public void setIncludeZero(Integer includeZero) { this.includeZero = includeZero; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
