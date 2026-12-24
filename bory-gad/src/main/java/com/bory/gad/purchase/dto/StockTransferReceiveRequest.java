package com.bory.gad.purchase.dto;

import java.util.List;

/** 调拨调入确认请求。 */
public class StockTransferReceiveRequest {

    private List<StockTransferReceiveItem> items;

    public List<StockTransferReceiveItem> getItems() { return items; }
    public void setItems(List<StockTransferReceiveItem> items) { this.items = items; }
}
