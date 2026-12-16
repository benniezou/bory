package com.bory.gad.asset.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 资产采购关联，对应数据库表 asset_purchase_relation
 *
 * @author bory
 * @date 2026-12-02
 */
@TableName("asset_purchase_relation")
public class AssetPurchaseRelation extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键（雪花ID） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 公司ID（V1固定1） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long companyId;

    /** 资产ID（asset_info.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long assetId;

    /** 采购订单ID（快照，不建外键） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long purchaseOrderId;

    /** 采购订单号快照 */
    private String purchaseOrderNo;

    /** 采购收货单ID（快照） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long receiptId;

    /** 采购收货单号快照 */
    private String receiptNo;

    /** 收货明细行ID（反向溯源幂等根） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long receiptItemId;

    /** 待转固池行ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long capitalizationId;

    /** 供应商ID（快照） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long supplierId;

    /** 供应商名称快照 */
    private String supplierName;

    /** 质保到期日 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate warrantyExpireDate;

    /** 来源单价（= 资产原值口径） */
    private BigDecimal unitPrice;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }

    public Long getAssetId() { return assetId; }
    public void setAssetId(Long assetId) { this.assetId = assetId; }

    public Long getPurchaseOrderId() { return purchaseOrderId; }
    public void setPurchaseOrderId(Long purchaseOrderId) { this.purchaseOrderId = purchaseOrderId; }

    public String getPurchaseOrderNo() { return purchaseOrderNo; }
    public void setPurchaseOrderNo(String purchaseOrderNo) { this.purchaseOrderNo = purchaseOrderNo; }

    public Long getReceiptId() { return receiptId; }
    public void setReceiptId(Long receiptId) { this.receiptId = receiptId; }

    public String getReceiptNo() { return receiptNo; }
    public void setReceiptNo(String receiptNo) { this.receiptNo = receiptNo; }

    public Long getReceiptItemId() { return receiptItemId; }
    public void setReceiptItemId(Long receiptItemId) { this.receiptItemId = receiptItemId; }

    public Long getCapitalizationId() { return capitalizationId; }
    public void setCapitalizationId(Long capitalizationId) { this.capitalizationId = capitalizationId; }

    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }

    public String getSupplierName() { return supplierName; }
    public void setSupplierName(String supplierName) { this.supplierName = supplierName; }

    public LocalDate getWarrantyExpireDate() { return warrantyExpireDate; }
    public void setWarrantyExpireDate(LocalDate warrantyExpireDate) { this.warrantyExpireDate = warrantyExpireDate; }

    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }
}
