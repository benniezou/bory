package com.bory.gad.purchase.dto;

import java.util.List;

/** 盘点实盘录入请求。 */
public class StockCountEntryRequest {

    private List<StockCountEntryItem> items;

    public List<StockCountEntryItem> getItems() { return items; }
    public void setItems(List<StockCountEntryItem> items) { this.items = items; }
}
