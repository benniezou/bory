package com.bory.fms.asset.domain.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 收货确认生成待转固行的中性入参。
 * <p>由采购模块组装后传入。刻意不含任何 com.bory.purchase.* 类型，
 * 避免 asset 反向依赖 purchase 的类型形成编译期环。</p>
 */
public class AssetCapitalizationSourceCommand
{
    private Long receiptId;
    private String receiptNo;
    private LocalDate receiptDate;
    private Long supplierId;
    private String supplierName;
    private Long poId;
    private String poNo;
    private List<Line> lines;

    public Long getReceiptId() { return receiptId; }
    public void setReceiptId(Long receiptId) { this.receiptId = receiptId; }
    public String getReceiptNo() { return receiptNo; }
    public void setReceiptNo(String receiptNo) { this.receiptNo = receiptNo; }
    public LocalDate getReceiptDate() { return receiptDate; }
    public void setReceiptDate(LocalDate receiptDate) { this.receiptDate = receiptDate; }
    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
    public String getSupplierName() { return supplierName; }
    public void setSupplierName(String supplierName) { this.supplierName = supplierName; }
    public Long getPoId() { return poId; }
    public void setPoId(Long poId) { this.poId = poId; }
    public String getPoNo() { return poNo; }
    public void setPoNo(String poNo) { this.poNo = poNo; }
    public List<Line> getLines() { return lines; }
    public void setLines(List<Line> lines) { this.lines = lines; }

    /** 收货明细行：qualifiedQty 为 0 的行由服务端跳过 */
    public static class Line
    {
        private Long receiptItemId;
        private Long poItemId;
        private Long materialId;
        private String materialCode;
        private String materialName;
        private String specModel;
        private String unitName;
        private BigDecimal qualifiedQty;
        private BigDecimal unitPrice;
        private String assetCategory;

        public Long getReceiptItemId() { return receiptItemId; }
        public void setReceiptItemId(Long receiptItemId) { this.receiptItemId = receiptItemId; }
        public Long getPoItemId() { return poItemId; }
        public void setPoItemId(Long poItemId) { this.poItemId = poItemId; }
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
        public BigDecimal getQualifiedQty() { return qualifiedQty; }
        public void setQualifiedQty(BigDecimal qualifiedQty) { this.qualifiedQty = qualifiedQty; }
        public BigDecimal getUnitPrice() { return unitPrice; }
        public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }
        public String getAssetCategory() { return assetCategory; }
        public void setAssetCategory(String assetCategory) { this.assetCategory = assetCategory; }
    }
}
