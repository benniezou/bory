package com.bory.qc.domain.vo;

import java.util.ArrayList;
import java.util.List;

import com.bory.qc.domain.QcInspLot;
import com.bory.qc.domain.QcInspResult;
import com.bory.qc.domain.QcInspStockLink;
import com.bory.qc.domain.QcItem;

/**
 * 检验批详情
 * <p>
 * 一次返回主档、库存关联（联 inv_balance 补 locationCode）、
 * 基线检验项目与实测结果合并视图，以及原始结果行。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
public class QcLotDetailVO
{
    /** 检验批主档 */
    private QcInspLot lot;

    /** 待检库存关联（含库位编码快照） */
    private List<StockLinkVO> stockLinks = new ArrayList<>();

    /** 基线检验项目 × 实测结果合并视图 */
    private List<ItemResultVO> items = new ArrayList<>();

    /** 实测结果原始行 */
    private List<QcInspResult> results = new ArrayList<>();

    public QcInspLot getLot() { return lot; }
    public void setLot(QcInspLot lot) { this.lot = lot; }

    public List<StockLinkVO> getStockLinks() { return stockLinks; }
    public void setStockLinks(List<StockLinkVO> stockLinks) { this.stockLinks = stockLinks; }

    public List<ItemResultVO> getItems() { return items; }
    public void setItems(List<ItemResultVO> items) { this.items = items; }

    public List<QcInspResult> getResults() { return results; }
    public void setResults(List<QcInspResult> results) { this.results = results; }

    /**
     * 库存关联视图：桥接行 + 余额行库位编码。
     */
    public static class StockLinkVO
    {
        /** 桥接行 */
        private QcInspStockLink link;

        /** 库位编码（inv_balance.location_code） */
        private String locationCode;

        public QcInspStockLink getLink() { return link; }
        public void setLink(QcInspStockLink link) { this.link = link; }

        public String getLocationCode() { return locationCode; }
        public void setLocationCode(String locationCode) { this.locationCode = locationCode; }
    }

    /**
     * 检验项目视图：基线项目定义 + 该项全部实测结果。
     */
    public static class ItemResultVO
    {
        /** 基线检验项目 */
        private QcItem item;

        /** 该项实测结果（按样本序号） */
        private List<QcInspResult> results = new ArrayList<>();

        public QcItem getItem() { return item; }
        public void setItem(QcItem item) { this.item = item; }

        public List<QcInspResult> getResults() { return results; }
        public void setResults(List<QcInspResult> results) { this.results = results; }
    }
}
