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

    /** 含税单价（原币）：收货时服务端按订单行 unit_price 落库；入参只读（BORY-12-0147） */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private BigDecimal price;

    /** 采购单价：来源同上（订单行含税单价），供对账溯源；入参只读 */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    @TableField("po_price")
    private BigDecimal poPrice;

    /** 行汇率（明细行实际使用值）：与单头同源；入参只读 */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private BigDecimal rate;

    /** 行税点（percent-number）：订单行税率，缺省继承订单头；入参只读 */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    @TableField("taxrate")
    private BigDecimal taxrate;

    /** 原币未税金额（含税到货金额 ÷ (1 + 税点/100)）；入参只读 */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private BigDecimal oamt;

    /** 原币税额（含税到货金额 - 原币未税金额）；入参只读 */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private BigDecimal otax;

    /** 本币未税金额（oamt × 汇率，2 位 HALF_UP）；入参只读 */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private BigDecimal amt;

    /** 本币税额（otax × 汇率，2 位 HALF_UP）；入参只读 */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private BigDecimal tax;

    /** 单价是否含税（Y 是）：采购行口径固定 Y；入参只读 */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    @TableField("includetax")
    private String includeTax;

    /** 物料编码快照：收货时服务端写入；入参只读 */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private String materialCode;

    /** 物料名称快照：收货时服务端写入；入参只读 */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private String materialName;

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

    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }

    public BigDecimal getPoPrice() { return poPrice; }
    public void setPoPrice(BigDecimal poPrice) { this.poPrice = poPrice; }

    public BigDecimal getRate() { return rate; }
    public void setRate(BigDecimal rate) { this.rate = rate; }

    public BigDecimal getTaxrate() { return taxrate; }
    public void setTaxrate(BigDecimal taxrate) { this.taxrate = taxrate; }

    public BigDecimal getOamt() { return oamt; }
    public void setOamt(BigDecimal oamt) { this.oamt = oamt; }

    public BigDecimal getOtax() { return otax; }
    public void setOtax(BigDecimal otax) { this.otax = otax; }

    public BigDecimal getAmt() { return amt; }
    public void setAmt(BigDecimal amt) { this.amt = amt; }

    public BigDecimal getTax() { return tax; }
    public void setTax(BigDecimal tax) { this.tax = tax; }

    public String getIncludeTax() { return includeTax; }
    public void setIncludeTax(String includeTax) { this.includeTax = includeTax; }

    public String getMaterialCode() { return materialCode; }
    public void setMaterialCode(String materialCode) { this.materialCode = materialCode; }

    public String getMaterialName() { return materialName; }
    public void setMaterialName(String materialName) { this.materialName = materialName; }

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
                .append("price", getPrice())
                .append("poPrice", getPoPrice())
                .append("rate", getRate())
                .append("taxrate", getTaxrate())
                .append("oamt", getOamt())
                .append("otax", getOtax())
                .append("amt", getAmt())
                .append("tax", getTax())
                .append("includeTax", getIncludeTax())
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
