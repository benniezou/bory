package com.bory.sales.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 销售发货单主档，对应数据库表 sales_delivery
 * <p>
 * 一张发货单只能引用一张已审核/部分发货的销售订单；过账时生成
 * issue_type=SALES_OUT 的库存出库单并核销预占，回写订单行已发数量。
 * 状态机：待拣货 DRAFT → 已出库 POSTED / 已作废 CANCELLED（仅草稿可作废）。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
@TableName("sales_delivery")
public class SalesDelivery extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 发货单号：编码中心 SALES_DELIVERY 发号 */
    private String deliveryNo;

    /** 销售订单ID */
    @JsonSerialize(using = ToStringSerializer.class)
    @NotNull(message = "请选择销售订单")
    private Long orderId;

    /** 销售订单号快照 */
    private String orderNo;

    /** 客户ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long customerId;

    /** 客户编码快照 */
    private String customerCode;

    /** 客户名称快照 */
    private String customerName;

    /** 发货仓库ID（site.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long warehouseSiteId;

    /** 仓库名称快照 */
    private String warehouseName;

    /** 收货人快照 */
    private String receiverName;

    /** 收货电话快照 */
    private String receiverPhone;

    /** 收货地址全文快照 */
    private String shippingAddress;

    /** 承运商 */
    private String carrierName;

    /** 运单号 */
    private String trackingNo;

    /** 计划发货日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate plannedShipDate;

    /** 实际出库时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime actualShipTime;

    /** 库存出库单ID（inv_issue.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long stockDocId;

    /** 库存出库单号快照 */
    private String stockDocNo;

    /** 发货单状态：字典 erp_delivery_status */
    private String deliveryStatus;

    /** 发货总数量（基本单位） */
    private BigDecimal totalShipQty;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

    /** 发货明细行，非数据库字段 */
    @TableField(exist = false)
    private List<SalesDeliveryLine> lines;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getDeliveryNo() { return deliveryNo; }
    public void setDeliveryNo(String deliveryNo) { this.deliveryNo = deliveryNo; }

    public Long getOrderId() { return orderId; }
    public void setOrderId(Long orderId) { this.orderId = orderId; }

    public String getOrderNo() { return orderNo; }
    public void setOrderNo(String orderNo) { this.orderNo = orderNo; }

    public Long getCustomerId() { return customerId; }
    public void setCustomerId(Long customerId) { this.customerId = customerId; }

    public String getCustomerCode() { return customerCode; }
    public void setCustomerCode(String customerCode) { this.customerCode = customerCode; }

    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }

    public Long getWarehouseSiteId() { return warehouseSiteId; }
    public void setWarehouseSiteId(Long warehouseSiteId) { this.warehouseSiteId = warehouseSiteId; }

    public String getWarehouseName() { return warehouseName; }
    public void setWarehouseName(String warehouseName) { this.warehouseName = warehouseName; }

    public String getReceiverName() { return receiverName; }
    public void setReceiverName(String receiverName) { this.receiverName = receiverName; }

    public String getReceiverPhone() { return receiverPhone; }
    public void setReceiverPhone(String receiverPhone) { this.receiverPhone = receiverPhone; }

    public String getShippingAddress() { return shippingAddress; }
    public void setShippingAddress(String shippingAddress) { this.shippingAddress = shippingAddress; }

    public String getCarrierName() { return carrierName; }
    public void setCarrierName(String carrierName) { this.carrierName = carrierName; }

    public String getTrackingNo() { return trackingNo; }
    public void setTrackingNo(String trackingNo) { this.trackingNo = trackingNo; }

    public LocalDate getPlannedShipDate() { return plannedShipDate; }
    public void setPlannedShipDate(LocalDate plannedShipDate) { this.plannedShipDate = plannedShipDate; }

    public LocalDateTime getActualShipTime() { return actualShipTime; }
    public void setActualShipTime(LocalDateTime actualShipTime) { this.actualShipTime = actualShipTime; }

    public Long getStockDocId() { return stockDocId; }
    public void setStockDocId(Long stockDocId) { this.stockDocId = stockDocId; }

    public String getStockDocNo() { return stockDocNo; }
    public void setStockDocNo(String stockDocNo) { this.stockDocNo = stockDocNo; }

    public String getDeliveryStatus() { return deliveryStatus; }
    public void setDeliveryStatus(String deliveryStatus) { this.deliveryStatus = deliveryStatus; }

    public BigDecimal getTotalShipQty() { return totalShipQty; }
    public void setTotalShipQty(BigDecimal totalShipQty) { this.totalShipQty = totalShipQty; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }

    public List<SalesDeliveryLine> getLines() { return lines; }
    public void setLines(List<SalesDeliveryLine> lines) { this.lines = lines; }
}
