package com.bory.gad.dorm.fee.dto;

/** 宿舍费用账单明细分页查询（必传账单ID，公司归属经父账单校验）。 */
public class DormBillLineQuery {

    private Long companyId;
    private Long billId;
    private String feeType;
    private Long feeRuleId;
    private String keyword;
    private long pageNum = 1L;
    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getBillId() { return billId; }
    public void setBillId(Long billId) { this.billId = billId; }
    public String getFeeType() { return feeType; }
    public void setFeeType(String feeType) { this.feeType = feeType; }
    public Long getFeeRuleId() { return feeRuleId; }
    public void setFeeRuleId(Long feeRuleId) { this.feeRuleId = feeRuleId; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
