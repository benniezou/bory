package com.bory.eam.repair.domain.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * 维修备件领料草稿的中性入参。
 * <p>由资产模块组装后经 {@code IRepairPartIssuePort} 传入库存模块；
 * 刻意不含任何 com.bory.inventory.* 类型，避免 asset 反向依赖库存类型形成编译期环。</p>
 */
public class RepairPartIssueCommand
{
    private String issueType;
    private String sourceDocType;
    private Long sourceDocId;
    private String sourceDocNo;
    private Long warehouseSiteId;
    private String handlerName;
    private String receivingDept;
    private List<Item> items;

    public String getIssueType() { return issueType; }
    public void setIssueType(String issueType) { this.issueType = issueType; }
    public String getSourceDocType() { return sourceDocType; }
    public void setSourceDocType(String sourceDocType) { this.sourceDocType = sourceDocType; }
    public Long getSourceDocId() { return sourceDocId; }
    public void setSourceDocId(Long sourceDocId) { this.sourceDocId = sourceDocId; }
    public String getSourceDocNo() { return sourceDocNo; }
    public void setSourceDocNo(String sourceDocNo) { this.sourceDocNo = sourceDocNo; }
    public Long getWarehouseSiteId() { return warehouseSiteId; }
    public void setWarehouseSiteId(Long warehouseSiteId) { this.warehouseSiteId = warehouseSiteId; }
    public String getHandlerName() { return handlerName; }
    public void setHandlerName(String handlerName) { this.handlerName = handlerName; }
    public String getReceivingDept() { return receivingDept; }
    public void setReceivingDept(String receivingDept) { this.receivingDept = receivingDept; }
    public List<Item> getItems() { return items; }
    public void setItems(List<Item> items) { this.items = items; }

    /** 领料明细行 */
    public static class Item
    {
        private Long sourceLineId;
        private Long materialId;
        private BigDecimal issueQty;
        private String lotNo;
        private Long zoneSiteId;
        private Long locationSiteId;

        public Long getSourceLineId() { return sourceLineId; }
        public void setSourceLineId(Long sourceLineId) { this.sourceLineId = sourceLineId; }
        public Long getMaterialId() { return materialId; }
        public void setMaterialId(Long materialId) { this.materialId = materialId; }
        public BigDecimal getIssueQty() { return issueQty; }
        public void setIssueQty(BigDecimal issueQty) { this.issueQty = issueQty; }
        public String getLotNo() { return lotNo; }
        public void setLotNo(String lotNo) { this.lotNo = lotNo; }
        public Long getZoneSiteId() { return zoneSiteId; }
        public void setZoneSiteId(Long zoneSiteId) { this.zoneSiteId = zoneSiteId; }
        public Long getLocationSiteId() { return locationSiteId; }
        public void setLocationSiteId(Long locationSiteId) { this.locationSiteId = locationSiteId; }
    }
}
