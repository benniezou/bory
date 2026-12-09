package com.bory.inventory.domain.dto;

import java.util.List;

/**
 * 库存查询条件
 * <p>
 * 仓库/库区/库位均为 site 地点树节点 ID，名称与编码已冗余在 inv_balance，
 * 查询结果无需回查主数据。onlyInStock 用于只看有货行。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
public class StockQueryRequest
{
    /** 页码 */
    private Integer pageNum = 1;

    /** 每页条数 */
    private Integer pageSize = 20;

    /** 物料编码（模糊） */
    private String materialCode;

    /** 物料名称（模糊） */
    private String materialName;

    /** 仓库ID（site.id） */
    private Long warehouseSiteId;

    /** 库区ID（site.id） */
    private Long zoneSiteId;

    /** 库位ID（site.id） */
    private Long locationSiteId;

    /** 批次号（模糊） */
    private String lotNo;

    /** 库存状态：字典 erp_inv_stock_status */
    private String stockStatus;

    /** 库存状态多选 */
    private List<String> stockStatusList;

    /** 仅在库数量大于 0 的行 */
    private Boolean onlyInStock = Boolean.FALSE;

    public Integer getPageNum() { return pageNum; }
    public void setPageNum(Integer pageNum) { this.pageNum = pageNum; }

    public Integer getPageSize() { return pageSize; }
    public void setPageSize(Integer pageSize) { this.pageSize = pageSize; }

    public String getMaterialCode() { return materialCode; }
    public void setMaterialCode(String materialCode) { this.materialCode = materialCode; }

    public String getMaterialName() { return materialName; }
    public void setMaterialName(String materialName) { this.materialName = materialName; }

    public Long getWarehouseSiteId() { return warehouseSiteId; }
    public void setWarehouseSiteId(Long warehouseSiteId) { this.warehouseSiteId = warehouseSiteId; }

    public Long getZoneSiteId() { return zoneSiteId; }
    public void setZoneSiteId(Long zoneSiteId) { this.zoneSiteId = zoneSiteId; }

    public Long getLocationSiteId() { return locationSiteId; }
    public void setLocationSiteId(Long locationSiteId) { this.locationSiteId = locationSiteId; }

    public String getLotNo() { return lotNo; }
    public void setLotNo(String lotNo) { this.lotNo = lotNo; }

    public String getStockStatus() { return stockStatus; }
    public void setStockStatus(String stockStatus) { this.stockStatus = stockStatus; }

    public List<String> getStockStatusList() { return stockStatusList; }
    public void setStockStatusList(List<String> stockStatusList) { this.stockStatusList = stockStatusList; }

    public Boolean getOnlyInStock() { return onlyInStock; }
    public void setOnlyInStock(Boolean onlyInStock) { this.onlyInStock = onlyInStock; }
}
