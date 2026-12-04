package com.bory.sales.domain;

import java.math.BigDecimal;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 可核销预占视图（非库对象）
 * <p>
 * 订单未发量查询时随行返回：发货单拣货必须按预占的余额维度（库区/库位/批次/状态）
 * 精确匹配，否则出库引擎 settleReservation 会拒绝核销。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
public class SalesReservationView
{
    /** 预占ID（inv_reservation.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 预占单号 */
    private String reservationNo;

    /** 关联库存余额ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long balanceId;

    /** 库区ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long zoneSiteId;

    /** 库区名称 */
    private String zoneName;

    /** 库位ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long locationSiteId;

    /** 库位编码 */
    private String locationCode;

    /** 库位名称 */
    private String locationName;

    /** 批次号 */
    private String lotNo;

    /** 库存状态 */
    private String stockStatus;

    /** 预占数量 */
    private BigDecimal reservedQty;

    /** 已核销数量 */
    private BigDecimal fulfilledQty;

    /** 可发余量 = 预占 - 已核销 */
    private BigDecimal remainingQty;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getReservationNo() { return reservationNo; }
    public void setReservationNo(String reservationNo) { this.reservationNo = reservationNo; }

    public Long getBalanceId() { return balanceId; }
    public void setBalanceId(Long balanceId) { this.balanceId = balanceId; }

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

    public BigDecimal getReservedQty() { return reservedQty; }
    public void setReservedQty(BigDecimal reservedQty) { this.reservedQty = reservedQty; }

    public BigDecimal getFulfilledQty() { return fulfilledQty; }
    public void setFulfilledQty(BigDecimal fulfilledQty) { this.fulfilledQty = fulfilledQty; }

    public BigDecimal getRemainingQty() { return remainingQty; }
    public void setRemainingQty(BigDecimal remainingQty) { this.remainingQty = remainingQty; }
}
