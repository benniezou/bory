package com.bory.purchase.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 采购订单明细表，对应数据库表 purchase_order_item
 * <p>
 * received_qty / qualified_qty / line_status 三个字段只由收货单回写（收货确认或作废），
 * 前端编辑订单时原样保留，服务端在 syncItems 里重新取旧值覆盖，避免越权改写执行进度。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
@TableName("purchase_order_item")
public class PurchaseOrderItem extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 采购订单主表ID */
    private Long poId;

    /** 来源采购申请明细ID（手工下单时为空） */
    private Long prItemId;

    /** 行号（10/20/30…） */
    private Integer lineNo;

    /** 物料ID（material.id） */
    @NotNull(message = "明细物料不能为空")
    private Long materialId;

    /** 采购计量单位ID：存字典 erp_material_unit 的 dict_code */
    @NotNull(message = "明细计量单位不能为空")
    private Long unitId;

    /** 订购数量 */
    @NotNull(message = "订购数量不能为空")
    @DecimalMin(value = "0.000001", message = "订购数量必须大于 0")
    private BigDecimal orderQty;

    /** 含税单价 */
    private BigDecimal unitPrice;

    /** 行税率（%） */
    private BigDecimal taxRate;

    /** 行不含税金额 */
    private BigDecimal untaxedAmount;

    /** 行税额 */
    private BigDecimal taxAmount;

    /** 行含税金额 */
    private BigDecimal totalAmount;

    /** 行交货日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate deliveryDate;

    /** 累计已收货数量（收货回写） */
    private BigDecimal receivedQty;

    /** 累计合格入库数量（收货回写） */
    private BigDecimal qualifiedQty;

    /** 行状态（0待到货 1部分到货 2已完成 3已关闭） */
    private String lineStatus;

    /** 资产类采购标识（1是 0否） */
    private String assetFlag;

    /** 资产大类：字典 erp_asset_category */
    private String assetCategory;

    /** 物料编码快照：保存时服务端写入；入参只读 */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private String materialCode;

    /** 物料名称快照：保存时服务端写入；入参只读 */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private String materialName;

    /** 规格型号，查询时回填 */
    @TableField(exist = false)
    private String specModel;

    /** 单位名称，查询时回填 */
    @TableField(exist = false)
    private String unitName;

    /** 剩余可收数量 = order_qty - received_qty，查询时回填 */
    @TableField(exist = false)
    private BigDecimal remainQty;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getPoId() { return poId; }
    public void setPoId(Long poId) { this.poId = poId; }

    public Long getPrItemId() { return prItemId; }
    public void setPrItemId(Long prItemId) { this.prItemId = prItemId; }

    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }

    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }

    public Long getUnitId() { return unitId; }
    public void setUnitId(Long unitId) { this.unitId = unitId; }

    public BigDecimal getOrderQty() { return orderQty; }
    public void setOrderQty(BigDecimal orderQty) { this.orderQty = orderQty; }

    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }

    public BigDecimal getTaxRate() { return taxRate; }
    public void setTaxRate(BigDecimal taxRate) { this.taxRate = taxRate; }

    public BigDecimal getUntaxedAmount() { return untaxedAmount; }
    public void setUntaxedAmount(BigDecimal untaxedAmount) { this.untaxedAmount = untaxedAmount; }

    public BigDecimal getTaxAmount() { return taxAmount; }
    public void setTaxAmount(BigDecimal taxAmount) { this.taxAmount = taxAmount; }

    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }

    public LocalDate getDeliveryDate() { return deliveryDate; }
    public void setDeliveryDate(LocalDate deliveryDate) { this.deliveryDate = deliveryDate; }

    public BigDecimal getReceivedQty() { return receivedQty; }
    public void setReceivedQty(BigDecimal receivedQty) { this.receivedQty = receivedQty; }

    public BigDecimal getQualifiedQty() { return qualifiedQty; }
    public void setQualifiedQty(BigDecimal qualifiedQty) { this.qualifiedQty = qualifiedQty; }

    public String getLineStatus() { return lineStatus; }
    public void setLineStatus(String lineStatus) { this.lineStatus = lineStatus; }

    public String getAssetFlag() { return assetFlag; }
    public void setAssetFlag(String assetFlag) { this.assetFlag = assetFlag; }

    public String getAssetCategory() { return assetCategory; }
    public void setAssetCategory(String assetCategory) { this.assetCategory = assetCategory; }

    public String getMaterialCode() { return materialCode; }
    public void setMaterialCode(String materialCode) { this.materialCode = materialCode; }

    public String getMaterialName() { return materialName; }
    public void setMaterialName(String materialName) { this.materialName = materialName; }

    public String getSpecModel() { return specModel; }
    public void setSpecModel(String specModel) { this.specModel = specModel; }

    public String getUnitName() { return unitName; }
    public void setUnitName(String unitName) { this.unitName = unitName; }

    public BigDecimal getRemainQty() { return remainQty; }
    public void setRemainQty(BigDecimal remainQty) { this.remainQty = remainQty; }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("id", getId())
                .append("poId", getPoId())
                .append("prItemId", getPrItemId())
                .append("lineNo", getLineNo())
                .append("materialId", getMaterialId())
                .append("unitId", getUnitId())
                .append("orderQty", getOrderQty())
                .append("unitPrice", getUnitPrice())
                .append("taxRate", getTaxRate())
                .append("untaxedAmount", getUntaxedAmount())
                .append("taxAmount", getTaxAmount())
                .append("totalAmount", getTotalAmount())
                .append("deliveryDate", getDeliveryDate())
                .append("receivedQty", getReceivedQty())
                .append("qualifiedQty", getQualifiedQty())
                .append("lineStatus", getLineStatus())
                .append("assetFlag", getAssetFlag())
                .append("assetCategory", getAssetCategory())
                .append("materialCode", getMaterialCode())
                .append("materialName", getMaterialName())
                .append("specModel", getSpecModel())
                .append("unitName", getUnitName())
                .append("remainQty", getRemainQty())
                .append("createBy", getCreateBy())
                .append("gmtCreate", getGmtCreate())
                .append("updateBy", getUpdateBy())
                .append("gmtModified", getGmtModified())
                .toString();
    }
}
