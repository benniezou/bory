package com.bory.gad.purchase.dto;

/**
 * 库存余额查询条件。
 *
 * <p>默认层级 L1（公司 + 物品汇总由前端聚合展示），本接口按明细维度（物品+库位+批次）返回，
 * {@code aggregateByItem=true} 时按物品汇总现存/预留/冻结/可用（02.2.8 §3.1）。
 */
public class StockBalanceQuery {

    private Long companyId;

    private Long itemId;

    private Long locationId;

    private String lotNo;

    /** 匹配物品编码/名称（先解析物品ID再过滤余额） */
    private String keyword;

    private boolean aggregateByItem;

    /** available/onHand/updatedAt，缺省 updatedAt */
    private String sortField;

    /** asc/desc，缺省 desc */
    private String sortOrder;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getItemId() { return itemId; }
    public void setItemId(Long itemId) { this.itemId = itemId; }
    public Long getLocationId() { return locationId; }
    public void setLocationId(Long locationId) { this.locationId = locationId; }
    public String getLotNo() { return lotNo; }
    public void setLotNo(String lotNo) { this.lotNo = lotNo; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public boolean isAggregateByItem() { return aggregateByItem; }
    public void setAggregateByItem(boolean aggregateByItem) { this.aggregateByItem = aggregateByItem; }
    public String getSortField() { return sortField; }
    public void setSortField(String sortField) { this.sortField = sortField; }
    public String getSortOrder() { return sortOrder; }
    public void setSortOrder(String sortOrder) { this.sortOrder = sortOrder; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
