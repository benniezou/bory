package com.bory.inventory.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 入库单明细，对应数据库表 inv_receipt_item
 * <p>
 * 录入数量按 conversion_rate 换算为基本单位后落库 base_qty；目标库存状态由
 * iqc_required 决定（需检进入 IQC_PENDING，免检进入 AVAILABLE），前端传值无效。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
@TableName("inv_receipt_item")
public class StockReceiptItem extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 入库单主ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long receiptId;

    /** 行号 */
    private Integer lineNo;

    /** 来源单据明细行ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sourceLineId;

    /** 物料ID（material.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId;

    /** 物料编码快照 */
    private String materialCode;

    /** 物料名称快照 */
    private String materialName;

    /** 规格型号快照 */
    private String specModel;

    /** 录入数量 */
    private BigDecimal inputQty;

    /** 录入单位 */
    private String inputUom;

    /** 单位换算系数（转基本单位） */
    private BigDecimal conversionRate;

    /** 基本单位数量（=录入数量×换算系数） */
    private BigDecimal baseQty;

    /** 基本计量单位ID（字典 erp_material_unit 的 dict_code） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long baseUnitId;

    /** 基本单位名称快照 */
    private String baseUom;

    /** 是否启用批次管理：0否 1是 */
    private Integer lotManaged;

    /** 批次号 */
    private String lotNo;

    /** 供应商批号 */
    private String supplierLotNo;

    /** 生产日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate productionDate;

    /** 有效期至 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate expiryDate;

    /** 目标库区ID（site.id，usage=ZONE） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long zoneSiteId;

    /** 目标库位ID（site.id，usage=BIN，必填） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long locationSiteId;

    /** 是否需要品质检验：0免检 1需检 */
    private Integer iqcRequired;

    /** 目标库存状态（由 iqc_required 推导） */
    private String targetStockStatus;

    /** 不含税单价快照 */
    private BigDecimal unitPriceTaxExcl;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getReceiptId() { return receiptId; }
    public void setReceiptId(Long receiptId) { this.receiptId = receiptId; }

    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }

    public Long getSourceLineId() { return sourceLineId; }
    public void setSourceLineId(Long sourceLineId) { this.sourceLineId = sourceLineId; }

    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }

    public String getMaterialCode() { return materialCode; }
    public void setMaterialCode(String materialCode) { this.materialCode = materialCode; }

    public String getMaterialName() { return materialName; }
    public void setMaterialName(String materialName) { this.materialName = materialName; }

    public String getSpecModel() { return specModel; }
    public void setSpecModel(String specModel) { this.specModel = specModel; }

    public BigDecimal getInputQty() { return inputQty; }
    public void setInputQty(BigDecimal inputQty) { this.inputQty = inputQty; }

    public String getInputUom() { return inputUom; }
    public void setInputUom(String inputUom) { this.inputUom = inputUom; }

    public BigDecimal getConversionRate() { return conversionRate; }
    public void setConversionRate(BigDecimal conversionRate) { this.conversionRate = conversionRate; }

    public BigDecimal getBaseQty() { return baseQty; }
    public void setBaseQty(BigDecimal baseQty) { this.baseQty = baseQty; }

    public Long getBaseUnitId() { return baseUnitId; }
    public void setBaseUnitId(Long baseUnitId) { this.baseUnitId = baseUnitId; }

    public String getBaseUom() { return baseUom; }
    public void setBaseUom(String baseUom) { this.baseUom = baseUom; }

    public Integer getLotManaged() { return lotManaged; }
    public void setLotManaged(Integer lotManaged) { this.lotManaged = lotManaged; }

    public String getLotNo() { return lotNo; }
    public void setLotNo(String lotNo) { this.lotNo = lotNo; }

    public String getSupplierLotNo() { return supplierLotNo; }
    public void setSupplierLotNo(String supplierLotNo) { this.supplierLotNo = supplierLotNo; }

    public LocalDate getProductionDate() { return productionDate; }
    public void setProductionDate(LocalDate productionDate) { this.productionDate = productionDate; }

    public LocalDate getExpiryDate() { return expiryDate; }
    public void setExpiryDate(LocalDate expiryDate) { this.expiryDate = expiryDate; }

    public Long getZoneSiteId() { return zoneSiteId; }
    public void setZoneSiteId(Long zoneSiteId) { this.zoneSiteId = zoneSiteId; }

    public Long getLocationSiteId() { return locationSiteId; }
    public void setLocationSiteId(Long locationSiteId) { this.locationSiteId = locationSiteId; }

    public Integer getIqcRequired() { return iqcRequired; }
    public void setIqcRequired(Integer iqcRequired) { this.iqcRequired = iqcRequired; }

    public String getTargetStockStatus() { return targetStockStatus; }
    public void setTargetStockStatus(String targetStockStatus) { this.targetStockStatus = targetStockStatus; }

    public BigDecimal getUnitPriceTaxExcl() { return unitPriceTaxExcl; }
    public void setUnitPriceTaxExcl(BigDecimal unitPriceTaxExcl) { this.unitPriceTaxExcl = unitPriceTaxExcl; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
