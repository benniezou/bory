package com.bory.gad.affair.seal.dto;

/** 印章档案列表查询条件（V2.1）。 */
public class SealQuery {

    private String sealType;

    private String sealStatus;

    private Long custodianEmployeeId;

    private Long locationId;

    private String keyword;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public String getSealType() { return sealType; }
    public void setSealType(String sealType) { this.sealType = sealType; }
    public String getSealStatus() { return sealStatus; }
    public void setSealStatus(String sealStatus) { this.sealStatus = sealStatus; }
    public Long getCustodianEmployeeId() { return custodianEmployeeId; }
    public void setCustodianEmployeeId(Long custodianEmployeeId) { this.custodianEmployeeId = custodianEmployeeId; }
    public Long getLocationId() { return locationId; }
    public void setLocationId(Long locationId) { this.locationId = locationId; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
