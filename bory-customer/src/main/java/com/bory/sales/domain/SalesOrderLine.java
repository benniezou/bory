package com.bory.sales.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 销售订单明细，对应数据库表 sales_order_line
 * <p>
 * reserved_qty 由审核预占回写，delivered_qty 由发货过账回写；
 * 未发量 = order_qty - delivered_qty，仅作为查询返回字段，不落库。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
@TableName("sales_order_line")
public class SalesOrderLine extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 销售订单主ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long orderId;

    /** 行号（10/20/30 步进） */
    private Integer lineNo;

    /** 关联合约明细行ID（customer_contract_line.id，可空；非空时受合约额度/价格硬控） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long contractLineId;

    /** 物料ID（material.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId;

    /** 物料编码快照 */
    private String materialCode;

    /** 物料名称快照 */
    private String materialName;

    /** 规格型号快照 */
    private String specModel;

    /** 基本计量单位ID（字典 erp_material_unit） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long baseUnitId;

    /** 基本单位名称快照 */
    private String baseUom;

    /** 订购数量（基本单位） */
    private BigDecimal orderQty;

    /** 已预占数量 */
    private BigDecimal reservedQty;

    /** 已发货数量 */
    private BigDecimal deliveredQty;

    /** 不含税单价 */
    private BigDecimal unitPriceExclTax;

    /** 税率（百分比） */
    private BigDecimal taxRate;

    /** 含税单价 */
    private BigDecimal unitPriceInclTax;

    /** 不含税金额 */
    private BigDecimal amountExclTax;

    /** 税额 */
    private BigDecimal taxAmount;

    /** 含税金额 */
    private BigDecimal amountInclTax;

    /** 行要求交付日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate lineDeliveryDate;

    /** 行状态：字典 erp_so_line_status */
    private String lineStatus;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

    /** 未发数量 = 订购 - 已发货，非数据库字段 */
    @TableField(exist = false)
    private BigDecimal unshippedQty;

    /** 可核销预占明细（非数据库字段，仅未发量查询时填充） */
    @TableField(exist = false)
    private List<SalesReservationView> reservations;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getOrderId() { return orderId; }
    public void setOrderId(Long orderId) { this.orderId = orderId; }

    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }

    public Long getContractLineId() { return contractLineId; }
    public void setContractLineId(Long contractLineId) { this.contractLineId = contractLineId; }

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

    public BigDecimal getOrderQty() { return orderQty; }
    public void setOrderQty(BigDecimal orderQty) { this.orderQty = orderQty; }

    public BigDecimal getReservedQty() { return reservedQty; }
    public void setReservedQty(BigDecimal reservedQty) { this.reservedQty = reservedQty; }

    public BigDecimal getDeliveredQty() { return deliveredQty; }
    public void setDeliveredQty(BigDecimal deliveredQty) { this.deliveredQty = deliveredQty; }

    public BigDecimal getUnshippedQty() { return unshippedQty; }
    public void setUnshippedQty(BigDecimal unshippedQty) { this.unshippedQty = unshippedQty; }

    public List<SalesReservationView> getReservations() { return reservations; }
    public void setReservations(List<SalesReservationView> reservations) { this.reservations = reservations; }

    public BigDecimal getUnitPriceExclTax() { return unitPriceExclTax; }
    public void setUnitPriceExclTax(BigDecimal unitPriceExclTax) { this.unitPriceExclTax = unitPriceExclTax; }

    public BigDecimal getTaxRate() { return taxRate; }
    public void setTaxRate(BigDecimal taxRate) { this.taxRate = taxRate; }

    public BigDecimal getUnitPriceInclTax() { return unitPriceInclTax; }
    public void setUnitPriceInclTax(BigDecimal unitPriceInclTax) { this.unitPriceInclTax = unitPriceInclTax; }

    public BigDecimal getAmountExclTax() { return amountExclTax; }
    public void setAmountExclTax(BigDecimal amountExclTax) { this.amountExclTax = amountExclTax; }

    public BigDecimal getTaxAmount() { return taxAmount; }
    public void setTaxAmount(BigDecimal taxAmount) { this.taxAmount = taxAmount; }

    public BigDecimal getAmountInclTax() { return amountInclTax; }
    public void setAmountInclTax(BigDecimal amountInclTax) { this.amountInclTax = amountInclTax; }

    public LocalDate getLineDeliveryDate() { return lineDeliveryDate; }
    public void setLineDeliveryDate(LocalDate lineDeliveryDate) { this.lineDeliveryDate = lineDeliveryDate; }

    public String getLineStatus() { return lineStatus; }
    public void setLineStatus(String lineStatus) { this.lineStatus = lineStatus; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
