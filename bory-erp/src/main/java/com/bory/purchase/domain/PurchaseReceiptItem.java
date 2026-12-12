package com.bory.purchase.domain;

import java.math.BigDecimal;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 采购收货明细表，对应数据库表 purchase_receipt_item
 * <p>
 * 落库的物料与单位由服务端按关联订单明细回写，前端只需要给出 po_item_id 与四个数量；
 * 数量恒等式「合格 + 不合格 + 拒收 = 本次到货」由服务层校验，库端没有约束兜底。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
@TableName("purchase_receipt_item")
public class PurchaseReceiptItem extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 采购收货单主表ID */
    private Long receiptId;

    /** 采购订单明细ID */
    @NotNull(message = "收货明细必须关联采购订单明细")
    private Long poItemId;

    /** 行号（10/20/30…） */
    private Integer lineNo;

    /** 物料ID：按关联订单明细回写 */
    private Long materialId;

    /** 计量单位ID：按关联订单明细回写 */
    private Long unitId;

    /** 本次到货数量 */
    @NotNull(message = "本次到货数量不能为空")
    @DecimalMin(value = "0.000001", message = "本次到货数量必须大于 0")
    private BigDecimal arrivalQty;

    /** 合格数量 */
    private BigDecimal qualifiedQty;

    /** 不合格数量 */
    private BigDecimal unqualifiedQty;

    /** 拒收/退回数量 */
    private BigDecimal rejectedQty;

    /** 入库仓库ID（仓储主数据未接入，暂存原始ID） */
    private Long warehouseId;

    /** 入库库位ID */
    private Long locationId;

    /** 批次号 */
    private String batchNo;

    /** 物料编码快照：收货时服务端写入；入参只读 */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private String materialCode;

    /** 物料名称快照：收货时服务端写入；入参只读 */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private String materialName;

    /** 不含税单价快照，来自订单含税单价换算 */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private BigDecimal price;

    /** 税率（%）快照，来自订单行 */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    @TableField("taxrate")
    private BigDecimal taxRate;

    /** 税额快照 */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private BigDecimal tax;

    /** 原始税额快照 */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private BigDecimal otax;

    /** 规格型号，查询时回填 */
    @TableField(exist = false)
    private String specModel;

    /** 单位名称，查询时回填 */
    @TableField(exist = false)
    private String unitName;

    /** 资产类标识（来源订单行，查询时回填，不落库） */
    @TableField(exist = false)
    private String assetFlag;

    /** 资产大类（来源订单行，查询时回填，不落库） */
    @TableField(exist = false)
    private String assetCategory;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getReceiptId() { return receiptId; }
    public void setReceiptId(Long receiptId) { this.receiptId = receiptId; }

    public Long getPoItemId() { return poItemId; }
    public void setPoItemId(Long poItemId) { this.poItemId = poItemId; }

    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }

    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }

    public Long getUnitId() { return unitId; }
    public void setUnitId(Long unitId) { this.unitId = unitId; }

    public BigDecimal getArrivalQty() { return arrivalQty; }
    public void setArrivalQty(BigDecimal arrivalQty) { this.arrivalQty = arrivalQty; }

    public BigDecimal getQualifiedQty() { return qualifiedQty; }
    public void setQualifiedQty(BigDecimal qualifiedQty) { this.qualifiedQty = qualifiedQty; }

    public BigDecimal getUnqualifiedQty() { return unqualifiedQty; }
    public void setUnqualifiedQty(BigDecimal unqualifiedQty) { this.unqualifiedQty = unqualifiedQty; }

    public BigDecimal getRejectedQty() { return rejectedQty; }
    public void setRejectedQty(BigDecimal rejectedQty) { this.rejectedQty = rejectedQty; }

    public Long getWarehouseId() { return warehouseId; }
    public void setWarehouseId(Long warehouseId) { this.warehouseId = warehouseId; }

    public Long getLocationId() { return locationId; }
    public void setLocationId(Long locationId) { this.locationId = locationId; }

    public String getBatchNo() { return batchNo; }
    public void setBatchNo(String batchNo) { this.batchNo = batchNo; }

    public String getMaterialCode() { return materialCode; }
    public void setMaterialCode(String materialCode) { this.materialCode = materialCode; }

    public String getMaterialName() { return materialName; }
    public void setMaterialName(String materialName) { this.materialName = materialName; }

    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }

    public BigDecimal getTaxRate() { return taxRate; }
    public void setTaxRate(BigDecimal taxRate) { this.taxRate = taxRate; }

    public BigDecimal getTax() { return tax; }
    public void setTax(BigDecimal tax) { this.tax = tax; }

    public BigDecimal getOtax() { return otax; }
    public void setOtax(BigDecimal otax) { this.otax = otax; }

    public String getSpecModel() { return specModel; }
    public void setSpecModel(String specModel) { this.specModel = specModel; }

    public String getUnitName() { return unitName; }
    public void setUnitName(String unitName) { this.unitName = unitName; }

    public String getAssetFlag() { return assetFlag; }
    public void setAssetFlag(String assetFlag) { this.assetFlag = assetFlag; }

    public String getAssetCategory() { return assetCategory; }
    public void setAssetCategory(String assetCategory) { this.assetCategory = assetCategory; }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("id", getId())
                .append("receiptId", getReceiptId())
                .append("poItemId", getPoItemId())
                .append("lineNo", getLineNo())
                .append("materialId", getMaterialId())
                .append("unitId", getUnitId())
                .append("arrivalQty", getArrivalQty())
                .append("qualifiedQty", getQualifiedQty())
                .append("unqualifiedQty", getUnqualifiedQty())
                .append("rejectedQty", getRejectedQty())
                .append("warehouseId", getWarehouseId())
                .append("locationId", getLocationId())
                .append("batchNo", getBatchNo())
                .append("materialCode", getMaterialCode())
                .append("materialName", getMaterialName())
                .append("specModel", getSpecModel())
                .append("unitName", getUnitName())
                .append("assetFlag", getAssetFlag())
                .append("assetCategory", getAssetCategory())
                .append("createBy", getCreateBy())
                .append("gmtCreate", getGmtCreate())
                .append("updateBy", getUpdateBy())
                .append("gmtModified", getGmtModified())
                .toString();
    }
}
