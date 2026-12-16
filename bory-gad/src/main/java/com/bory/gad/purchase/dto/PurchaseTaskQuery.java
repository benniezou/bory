package com.bory.gad.purchase.dto;

/** 采购任务列表查询条件。 */
public class PurchaseTaskQuery {

    private Long companyId;

    /** 匹配任务编号/标题 */
    private String keyword;

    private Long requestId;

    private String status;

    private String acceptStatus;

    private String confirmStatus;

    private String demandType;

    private Long ownerUserId;

    /** 仅看分派给我的任务：后端注入操作人，不接受前端传他人ID（§6） */
    private Boolean onlyMine;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public Long getRequestId() { return requestId; }
    public void setRequestId(Long requestId) { this.requestId = requestId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getAcceptStatus() { return acceptStatus; }
    public void setAcceptStatus(String acceptStatus) { this.acceptStatus = acceptStatus; }
    public String getConfirmStatus() { return confirmStatus; }
    public void setConfirmStatus(String confirmStatus) { this.confirmStatus = confirmStatus; }
    public String getDemandType() { return demandType; }
    public void setDemandType(String demandType) { this.demandType = demandType; }
    public Long getOwnerUserId() { return ownerUserId; }
    public void setOwnerUserId(Long ownerUserId) { this.ownerUserId = ownerUserId; }
    public Boolean getOnlyMine() { return onlyMine; }
    public void setOnlyMine(Boolean onlyMine) { this.onlyMine = onlyMine; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
