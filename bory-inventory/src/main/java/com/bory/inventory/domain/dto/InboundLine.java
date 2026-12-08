package com.bory.inventory.domain.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 入库过账明细行：数量已是基本单位，单位换算由上游单据完成
 *
 * @author bory
 * @date 2026-11-30
 */
public class InboundLine
{
    /** 行号（幂等键组成部分，同一单据内必须唯一） */
    private Integer lineNo;

    /** 业务单据明细行ID */
    private Long docLineId;

    /** 物料ID（material.id） */
    private Long materialId;

    /** 物料编码快照 */
    private String materialCode;

    /** 物料名称快照 */
    private String materialName;

    /** 规格型号快照 */
    private String specModel;

    /** 基本计量单位ID（字典 erp_material_unit 的 dict_code） */
    private Long baseUnitId;

    /** 基本单位名称快照 */
    private String baseUom;

    /** 入库数量（基本单位，必须大于 0） */
    private BigDecimal qty;

    /** 目标库区ID（site.id，usage=ZONE） */
    private Long zoneSiteId;

    /** 目标库位ID（site.id，usage=BIN） */
    private Long locationSiteId;

    /** 批次号；空串表示无批次物料，不建批次档案 */
    private String lotNo;

    /** 供应商批号 */
    private String supplierLotNo;

    /** 生产日期 */
    private LocalDate productionDate;

    /** 有效期至 */
    private LocalDate expiryDate;

    /** 是否需要品质检验：需检进入 IQC_PENDING，免检进入 AVAILABLE */
    private boolean iqcRequired;

    /** 不含税单价（无则记 0） */
    private BigDecimal unitCost;

    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }

    public Long getDocLineId() { return docLineId; }
    public void setDocLineId(Long docLineId) { this.docLineId = docLineId; }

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

    public BigDecimal getQty() { return qty; }
    public void setQty(BigDecimal qty) { this.qty = qty; }

    public Long getZoneSiteId() { return zoneSiteId; }
    public void setZoneSiteId(Long zoneSiteId) { this.zoneSiteId = zoneSiteId; }

    public Long getLocationSiteId() { return locationSiteId; }
    public void setLocationSiteId(Long locationSiteId) { this.locationSiteId = locationSiteId; }

    public String getLotNo() { return lotNo; }
    public void setLotNo(String lotNo) { this.lotNo = lotNo; }

    public String getSupplierLotNo() { return supplierLotNo; }
    public void setSupplierLotNo(String supplierLotNo) { this.supplierLotNo = supplierLotNo; }

    public LocalDate getProductionDate() { return productionDate; }
    public void setProductionDate(LocalDate productionDate) { this.productionDate = productionDate; }

    public LocalDate getExpiryDate() { return expiryDate; }
    public void setExpiryDate(LocalDate expiryDate) { this.expiryDate = expiryDate; }

    public boolean isIqcRequired() { return iqcRequired; }
    public void setIqcRequired(boolean iqcRequired) { this.iqcRequired = iqcRequired; }

    public BigDecimal getUnitCost() { return unitCost; }
    public void setUnitCost(BigDecimal unitCost) { this.unitCost = unitCost; }
}
