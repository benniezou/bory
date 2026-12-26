package com.bory.eam.repair.domain.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * 维修备件登记入参（追加式：每次调用只新增行，不替换既有行）
 *
 * @author bory
 * @date 2026-12-04
 */
public class AssetRepairPartSaveDTO
{
    private List<Item> items;

    public List<Item> getItems() { return items; }
    public void setItems(List<Item> items) { this.items = items; }

    /** 一行备件：仓库/库区/库位三级必填（库存出库明细不接受空库位），批次按物料是否管控传 */
    public static class Item
    {
        private Long materialId;
        private BigDecimal planQty;
        private Long warehouseSiteId;
        private Long zoneSiteId;
        private Long locationSiteId;
        private String lotNo;

        public Long getMaterialId() { return materialId; }
        public void setMaterialId(Long materialId) { this.materialId = materialId; }

        public BigDecimal getPlanQty() { return planQty; }
        public void setPlanQty(BigDecimal planQty) { this.planQty = planQty; }

        public Long getWarehouseSiteId() { return warehouseSiteId; }
        public void setWarehouseSiteId(Long warehouseSiteId) { this.warehouseSiteId = warehouseSiteId; }

        public Long getZoneSiteId() { return zoneSiteId; }
        public void setZoneSiteId(Long zoneSiteId) { this.zoneSiteId = zoneSiteId; }

        public Long getLocationSiteId() { return locationSiteId; }
        public void setLocationSiteId(Long locationSiteId) { this.locationSiteId = locationSiteId; }

        public String getLotNo() { return lotNo; }
        public void setLotNo(String lotNo) { this.lotNo = lotNo; }
    }
}
