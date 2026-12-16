package com.bory.gad.asset.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 待转固资产池，对应数据库表 asset_capitalization
 * <p>一行 = 一条采购收货明细（receipt_item_id 为幂等根），
 * 转固确认后回写 capitalized_qty / capital_status / last_asset_id。</p>
 *
 * @author bory
 * @date 2026-12-04
 */
@TableName("asset_capitalization")
public class AssetCapitalization extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键（雪花ID） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 公司ID（V1固定1） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long companyId;

    /** 待转固单号（编码中心 ASSET_CAPITALIZATION 发号） */
    private String capitalizationNo;

    /** 采购收货单ID（purchase_receipt.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long receiptId;

    /** 收货单号快照 */
    private String receiptNo;

    /** 收货明细行ID（幂等根，purchase_receipt_item.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long receiptItemId;

    /** 采购订单ID（purchase_order.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long poId;

    /** 采购订单号快照 */
    private String poNo;

    /** 采购订单明细行ID（purchase_order_item.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long poItemId;

    /** 供应商ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long supplierId;

    /** 供应商名称快照 */
    private String supplierName;

    /** 物料ID（material.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId;

    /** 物料编码快照 */
    private String materialCode;

    /** 物料名称快照 */
    private String materialName;

    /** 规格型号快照 */
    private String specModel;

    /** 计量单位名（如「台」） */
    private String unitName;

    /** 资产大类快照：字典 erp_asset_category */
    private String assetCategory;

    /** 本行合格可转固总量 */
    private BigDecimal qualifiedQty;

    /** 已转固累计量 */
    private BigDecimal capitalizedQty;

    /** 来源单价（取订单行单价，资产原值口径） */
    private BigDecimal unitPrice;

    /** 验收日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate receiptDate;

    /** 状态：字典 erp_asset_capital_status */
    private String capitalStatus;

    /** 最近生成的资产卡ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long lastAssetId;

    /** 放弃转固原因 */
    private String discardReason;

    /** 更新人姓名快照 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateByName;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }

    public String getCapitalizationNo() { return capitalizationNo; }
    public void setCapitalizationNo(String capitalizationNo) { this.capitalizationNo = capitalizationNo; }

    public Long getReceiptId() { return receiptId; }
    public void setReceiptId(Long receiptId) { this.receiptId = receiptId; }

    public String getReceiptNo() { return receiptNo; }
    public void setReceiptNo(String receiptNo) { this.receiptNo = receiptNo; }

    public Long getReceiptItemId() { return receiptItemId; }
    public void setReceiptItemId(Long receiptItemId) { this.receiptItemId = receiptItemId; }

    public Long getPoId() { return poId; }
    public void setPoId(Long poId) { this.poId = poId; }

    public String getPoNo() { return poNo; }
    public void setPoNo(String poNo) { this.poNo = poNo; }

    public Long getPoItemId() { return poItemId; }
    public void setPoItemId(Long poItemId) { this.poItemId = poItemId; }

    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }

    public String getSupplierName() { return supplierName; }
    public void setSupplierName(String supplierName) { this.supplierName = supplierName; }

    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }

    public String getMaterialCode() { return materialCode; }
    public void setMaterialCode(String materialCode) { this.materialCode = materialCode; }

    public String getMaterialName() { return materialName; }
    public void setMaterialName(String materialName) { this.materialName = materialName; }

    public String getSpecModel() { return specModel; }
    public void setSpecModel(String specModel) { this.specModel = specModel; }

    public String getUnitName() { return unitName; }
    public void setUnitName(String unitName) { this.unitName = unitName; }

    public String getAssetCategory() { return assetCategory; }
    public void setAssetCategory(String assetCategory) { this.assetCategory = assetCategory; }

    public BigDecimal getQualifiedQty() { return qualifiedQty; }
    public void setQualifiedQty(BigDecimal qualifiedQty) { this.qualifiedQty = qualifiedQty; }

    public BigDecimal getCapitalizedQty() { return capitalizedQty; }
    public void setCapitalizedQty(BigDecimal capitalizedQty) { this.capitalizedQty = capitalizedQty; }

    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }

    public LocalDate getReceiptDate() { return receiptDate; }
    public void setReceiptDate(LocalDate receiptDate) { this.receiptDate = receiptDate; }

    public String getCapitalStatus() { return capitalStatus; }
    public void setCapitalStatus(String capitalStatus) { this.capitalStatus = capitalStatus; }

    public Long getLastAssetId() { return lastAssetId; }
    public void setLastAssetId(Long lastAssetId) { this.lastAssetId = lastAssetId; }

    public String getDiscardReason() { return discardReason; }
    public void setDiscardReason(String discardReason) { this.discardReason = discardReason; }

    public String getUpdateByName() { return updateByName; }
    public void setUpdateByName(String updateByName) { this.updateByName = updateByName; }
}
