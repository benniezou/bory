package com.bory.gad.purchase.dto;

/** 发票登记台账查询条件（期间按开票日归属）。 */
public class InvoiceQuery {

    private Long companyId;

    /** 票号 / 供应商名 模糊。 */
    private String keyword;

    private Long supplierId;

    /** yyyyMM，与 startDate/endDate 二选一，期间优先。 */
    private String periodKey;

    private String startDate;

    private String endDate;

    /** MANUAL / FMS_SYNC；留空查全部。 */
    private String registerChannel;

    /** 1 只看疑似重复。 */
    private Integer duplicateOnly;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
    public String getPeriodKey() { return periodKey; }
    public void setPeriodKey(String periodKey) { this.periodKey = periodKey; }
    public String getStartDate() { return startDate; }
    public void setStartDate(String startDate) { this.startDate = startDate; }
    public String getEndDate() { return endDate; }
    public void setEndDate(String endDate) { this.endDate = endDate; }
    public String getRegisterChannel() { return registerChannel; }
    public void setRegisterChannel(String registerChannel) { this.registerChannel = registerChannel; }
    public Integer getDuplicateOnly() { return duplicateOnly; }
    public void setDuplicateOnly(Integer duplicateOnly) { this.duplicateOnly = duplicateOnly; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
