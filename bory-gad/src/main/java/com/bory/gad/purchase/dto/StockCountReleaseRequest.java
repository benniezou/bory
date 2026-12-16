package com.bory.gad.purchase.dto;

import java.util.List;

/** 盘点释放（生成账面快照行）请求：ITEM 范围必须显式传入物品 ID。 */
public class StockCountReleaseRequest {

    private List<Long> itemIds;

    public List<Long> getItemIds() { return itemIds; }
    public void setItemIds(List<Long> itemIds) { this.itemIds = itemIds; }
}
