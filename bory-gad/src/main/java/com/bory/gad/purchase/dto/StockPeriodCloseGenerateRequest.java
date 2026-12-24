package com.bory.gad.purchase.dto;

/** 库存月结生成请求：按期间生成账面快照。 */
public class StockPeriodCloseGenerateRequest {


    /** YYYY-MM */
    private String periodCode;

    private String remark;

    public String getPeriodCode() { return periodCode; }
    public void setPeriodCode(String periodCode) { this.periodCode = periodCode; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
