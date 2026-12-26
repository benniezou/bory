package com.bory.eam.repair.domain.vo;

/**
 * 备件领料草稿只读视图（跨模块端口回传，不含库存模块类型）。
 */
public class RepairPartIssueDraftView
{
    private Long id;
    private String issueNo;
    private Long warehouseSiteId;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getIssueNo() { return issueNo; }
    public void setIssueNo(String issueNo) { this.issueNo = issueNo; }
    public Long getWarehouseSiteId() { return warehouseSiteId; }
    public void setWarehouseSiteId(Long warehouseSiteId) { this.warehouseSiteId = warehouseSiteId; }
}
