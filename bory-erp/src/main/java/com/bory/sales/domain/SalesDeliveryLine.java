package com.bory.sales.domain;

import java.math.BigDecimal;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 销售发货单明细，对应数据库表 sales_delivery_line
 * <p>
 * 拣货库区/库位/批次/预占与出库单保持一致：过账时按行构造 OutboundLine，
 * 携带 reservation_id 让库存引擎核销预占，而非走可用量扣减。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
@TableName("sales_delivery_line")
public class SalesDeliveryLine extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 发货单主ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deliveryId;

    /** 行号（10/20/30 步进） */
    private Integer lineNo;

    /** 销售订单明细行ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long orderLineId;

    /** 物料ID（material.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId;

    /** 物料编码快照 */
    private String materialCode;

    /** 物料名称快照 */
    private String materialName;

    /** 规格型号快照 */
    private String specModel;

    /** 基本计量单位ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long baseUnitId;

    /** 基本单位名称快照 */
    private String baseUom;

    /** 发货仓库ID（site.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long warehouseSiteId;

    /** 拣货库区ID（site.id，必填） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long zoneSiteId;

    /** 库区名称快照 */
    private String zoneName;

    /** 拣货库位ID（site.id，必填） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long locationSiteId;

    /** 库位编码快照 */
    private String locationCode;

    /** 库位名称快照 */
    private String locationName;

    /** 批次号（无批次物料为空串） */
    private String lotNo;

    /** 库存状态：字典 erp_inv_stock_status */
    private String stockStatus;

    /** 关联库存预占ID（inv_reservation.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long reservationId;

    /** 本次发货数量（基本单位） */
    private BigDecimal shipQty;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getDeliveryId() { return deliveryId; }
    public void setDeliveryId(Long deliveryId) { this.deliveryId = deliveryId; }

    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }

    public Long getOrderLineId() { return orderLineId; }
    public void setOrderLineId(Long orderLineId) { this.orderLineId = orderLineId; }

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

    public Long getWarehouseSiteId() { return warehouseSiteId; }
    public void setWarehouseSiteId(Long warehouseSiteId) { this.warehouseSiteId = warehouseSiteId; }

    public Long getZoneSiteId() { return zoneSiteId; }
    public void setZoneSiteId(Long zoneSiteId) { this.zoneSiteId = zoneSiteId; }

    public String getZoneName() { return zoneName; }
    public void setZoneName(String zoneName) { this.zoneName = zoneName; }

    public Long getLocationSiteId() { return locationSiteId; }
    public void setLocationSiteId(Long locationSiteId) { this.locationSiteId = locationSiteId; }

    public String getLocationCode() { return locationCode; }
    public void setLocationCode(String locationCode) { this.locationCode = locationCode; }

    public String getLocationName() { return locationName; }
    public void setLocationName(String locationName) { this.locationName = locationName; }

    public String getLotNo() { return lotNo; }
    public void setLotNo(String lotNo) { this.lotNo = lotNo; }

    public String getStockStatus() { return stockStatus; }
    public void setStockStatus(String stockStatus) { this.stockStatus = stockStatus; }

    public Long getReservationId() { return reservationId; }
    public void setReservationId(Long reservationId) { this.reservationId = reservationId; }

    public BigDecimal getShipQty() { return shipQty; }
    public void setShipQty(BigDecimal shipQty) { this.shipQty = shipQty; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
