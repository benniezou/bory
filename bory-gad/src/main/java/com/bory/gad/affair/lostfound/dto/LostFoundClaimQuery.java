package com.bory.gad.affair.lostfound.dto;

/** 失物认领申请列表查询条件。 */
public class LostFoundClaimQuery {

    private Long companyId;

    private String claimStatus;

    private Long lostFoundId;

    private Long claimantEmployeeId;

    /** 匹配认领单号/认领人姓名 */
    private String keyword;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getClaimStatus() { return claimStatus; }
    public void setClaimStatus(String claimStatus) { this.claimStatus = claimStatus; }
    public Long getLostFoundId() { return lostFoundId; }
    public void setLostFoundId(Long lostFoundId) { this.lostFoundId = lostFoundId; }
    public Long getClaimantEmployeeId() { return claimantEmployeeId; }
    public void setClaimantEmployeeId(Long claimantEmployeeId) { this.claimantEmployeeId = claimantEmployeeId; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
