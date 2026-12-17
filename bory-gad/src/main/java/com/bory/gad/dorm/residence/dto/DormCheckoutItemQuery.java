package com.bory.gad.dorm.residence.dto;

public class DormCheckoutItemQuery {
    private Long companyId;
    private Long checkoutApplicationId;
    private String itemType;
    private String itemCondition;
    private String keyword;
    private long pageNum;
    private long pageSize;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getCheckoutApplicationId() { return checkoutApplicationId; }
    public void setCheckoutApplicationId(Long checkoutApplicationId) { this.checkoutApplicationId = checkoutApplicationId; }
    public String getItemType() { return itemType; }
    public void setItemType(String itemType) { this.itemType = itemType; }
    public String getItemCondition() { return itemCondition; }
    public void setItemCondition(String itemCondition) { this.itemCondition = itemCondition; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
