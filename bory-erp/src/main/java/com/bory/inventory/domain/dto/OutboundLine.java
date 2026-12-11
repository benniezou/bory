package com.bory.inventory.domain.dto;

import java.math.BigDecimal;

/**
 * 出库过账明细行：数量已是基本单位，必须锁定到具体库位+批次+库存状态
 *
 * @author bory
 * @date 2026-11-30
 */
public class OutboundLine
{
    /** 行号（幂等键组成部分，同一单据内必须唯一） */
    private Integer lineNo;

    /** 业务单据明细行ID */
    private Long docLineId;

    /** 物料ID（material.id） */
    private Long materialId;

    /** 物料编码快照 */
    private String materialCode;

    /** 物料名称快照 */
    private String materialName;

    /** 基本单位名称快照 */
    private String baseUom;

    /** 出库数量（基本单位，必须大于 0） */
    private BigDecimal qty;

    /** 出库库区ID（site.id，usage=ZONE） */
    private Long zoneSiteId;

    /** 出库库位ID（site.id，usage=BIN） */
    private Long locationSiteId;

    /** 批次号；空串表示无批次物料 */
    private String lotNo;

    /** 库存状态：默认 AVAILABLE */
    private String stockStatus;

    /** 核销预占ID（可空；指定时扣减在库同时冲减预占） */
    private Long reservationId;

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

    public String getBaseUom() { return baseUom; }
    public void setBaseUom(String baseUom) { this.baseUom = baseUom; }

    public BigDecimal getQty() { return qty; }
    public void setQty(BigDecimal qty) { this.qty = qty; }

    public Long getZoneSiteId() { return zoneSiteId; }
    public void setZoneSiteId(Long zoneSiteId) { this.zoneSiteId = zoneSiteId; }

    public Long getLocationSiteId() { return locationSiteId; }
    public void setLocationSiteId(Long locationSiteId) { this.locationSiteId = locationSiteId; }

    public String getLotNo() { return lotNo; }
    public void setLotNo(String lotNo) { this.lotNo = lotNo; }

    public String getStockStatus() { return stockStatus; }
    public void setStockStatus(String stockStatus) { this.stockStatus = stockStatus; }

    public Long getReservationId() { return reservationId; }
    public void setReservationId(Long reservationId) { this.reservationId = reservationId; }
}
