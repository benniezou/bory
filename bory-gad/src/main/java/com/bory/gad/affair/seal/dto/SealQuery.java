package com.bory.gad.affair.seal.dto;

/** 印章档案列表查询条件。 */
public class SealQuery {

    private Long companyId;

    private String sealType;

    private String sealStatus;

    private Long custodianEmployeeId;

    /** 匹配印章编码/印章名称 */
    private String keyword;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getSealType() { return sealType; }
    public void setSealType(String sealType) { this.sealType = sealType; }
    public String getSealStatus() { return sealStatus; }
    public void setSealStatus(String sealStatus) { this.sealStatus = sealStatus; }
    public Long getCustodianEmployeeId() { return custodianEmployeeId; }
    public void setCustodianEmployeeId(Long custodianEmployeeId) { this.custodianEmployeeId = custodianEmployeeId; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
