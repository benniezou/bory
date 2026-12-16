package com.bory.gad.purchase.dto;

/** 库存月结生成请求：按期间生成账面快照。 */
public class StockPeriodCloseGenerateRequest {

    private Long companyId;

    /** YYYY-MM */
    private String periodCode;

    private String remark;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getPeriodCode() { return periodCode; }
    public void setPeriodCode(String periodCode) { this.periodCode = periodCode; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
