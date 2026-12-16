package com.bory.gad.purchase.dto;

import java.util.List;

/** 盘点复盘请求。 */
public class StockCountRecountRequest {

    private List<StockCountRecountItem> items;

    public List<StockCountRecountItem> getItems() { return items; }
    public void setItems(List<StockCountRecountItem> items) { this.items = items; }
}
