package com.bory.gad.purchase.dto;

/** 物品档案列表查询条件。 */
public class ItemQuery {

    private Long companyId;

    private String keyword;

    private Long categoryId;

    private String itemType;

    private String status;

    private Integer inventoryControl;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }
    public String getItemType() { return itemType; }
    public void setItemType(String itemType) { this.itemType = itemType; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Integer getInventoryControl() { return inventoryControl; }
    public void setInventoryControl(Integer inventoryControl) { this.inventoryControl = inventoryControl; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
