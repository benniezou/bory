package com.bory.inventory.domain.dto;

import java.math.BigDecimal;

/**
 * 调拨过账明细行：调出/调入库位均必填，批次与库存状态随行
 *
 * @author bory
 * @date 2026-11-30
 */
public class TransferLine
{
    /** 行号（幂等键组成部分） */
    private Integer lineNo;

    /** 调拨单明细行ID */
    private Long docLineId;

    /** 物料ID（material.id） */
    private Long materialId;

    /** 物料编码快照 */
    private String materialCode;

    /** 物料名称快照 */
    private String materialName;

    /** 规格型号快照（调入余额首建时落库） */
    private String specModel;

    /** 基本计量单位ID（调入余额首建时落库） */
    private Long baseUnitId;

    /** 基本单位名称快照 */
    private String baseUom;

    /** 调拨数量（基本单位，必须大于 0） */
    private BigDecimal qty;

    /** 调出库区ID（site.id） */
    private Long fromZoneSiteId;

    /** 调出库位ID（site.id） */
    private Long fromLocationSiteId;

    /** 调入库区ID（site.id） */
    private Long toZoneSiteId;

    /** 调入库位ID（site.id） */
    private Long toLocationSiteId;

    /** 批次号 */
    private String lotNo;

    /** 库存状态：默认 AVAILABLE */
    private String stockStatus;

    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }

    public Long getDocLineId() { return docLineId; }
    public void setDocLineId(Long docLineId) { this.docLineId = docLineId; }

    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }

    public String getMaterialCode() { return materialCode; }
    public void setMaterialCode(String materialCode) { this.materialCode = materialCode; }

    public String getMaterialName() { return materialName; }
    public void setMaterialName(String materialName) { this.materialName = materialName; }

    public String getSpecModel() { return specModel; }
    public void setSpecModel(String specModel) { this.specModel = specModel; }

    public Long getBaseUnitId() { return baseUnitId; }
    public void setBaseUnitId(Long baseUnitId) { this.baseUnitId = baseUnitId; }

    public String getBaseUom() { return baseUom; }
    public void setBaseUom(String baseUom) { this.baseUom = baseUom; }

    public BigDecimal getQty() { return qty; }
    public void setQty(BigDecimal qty) { this.qty = qty; }

    public Long getFromZoneSiteId() { return fromZoneSiteId; }
    public void setFromZoneSiteId(Long fromZoneSiteId) { this.fromZoneSiteId = fromZoneSiteId; }

    public Long getFromLocationSiteId() { return fromLocationSiteId; }
    public void setFromLocationSiteId(Long fromLocationSiteId) { this.fromLocationSiteId = fromLocationSiteId; }

    public Long getToZoneSiteId() { return toZoneSiteId; }
    public void setToZoneSiteId(Long toZoneSiteId) { this.toZoneSiteId = toZoneSiteId; }

    public Long getToLocationSiteId() { return toLocationSiteId; }
    public void setToLocationSiteId(Long toLocationSiteId) { this.toLocationSiteId = toLocationSiteId; }

    public String getLotNo() { return lotNo; }
    public void setLotNo(String lotNo) { this.lotNo = lotNo; }

    public String getStockStatus() { return stockStatus; }
    public void setStockStatus(String stockStatus) { this.stockStatus = stockStatus; }
}
