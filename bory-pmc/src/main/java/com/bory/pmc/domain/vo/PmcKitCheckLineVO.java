package com.bory.pmc.domain.vo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.bory.pmc.service.engine.PmcSupplyPool;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * PMC 齐套检查明细行视图。
 * <p>
 * 表内只有 allocated_qty / shortage_qty 汇总列；供应来源构成与「预计齐套日」
 * 在跑模拟时算出并按固定格式写进 line.remark，本视图的 items / earliestCoverDate
 * 由 remark 解析还原（remark 被 500 字符截断时可能少最后一段，属已知取舍）。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
public class PmcKitCheckLineVO
{
    /** 明细行ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 齐套检查单ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long checkId;

    /** 行号（10 步进） */
    private Integer lineNo;

    /** 生产工单ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long productionOrderId;

    /** 生产工单号快照 */
    private String productionOrderNo;

    /** 工单用料行ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long moMaterialId;

    /** 物料ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId;

    /** 物料编码快照 */
    private String materialCode;

    /** 物料名称快照 */
    private String materialName;

    /** 基本计量单位ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long baseUnitId;

    /** 基本单位名称快照 */
    private String baseUom;

    /** 待领需求量（required − issued + returned） */
    private BigDecimal requiredQty;

    /** 本次模拟分配到的供应量 */
    private BigDecimal allocatedQty;

    /** 缺口 = max(待领 − 分配, 0) */
    private BigDecimal shortageQty;

    /** 需求日期（工单计划完工日） */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate requiredDate;

    /** 行状态：KITTING可齐套/SHORTAGE缺料 */
    private String lineStatus;

    /** 备注（含供应来源摘要与预计齐套日） */
    private String remark;

    /** 预计齐套日（缺料行按当前池内剩余供应推算，供应总量仍不足为 null） */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate earliestCoverDate;

    /** 本次分配用到的供应来源明细（由 remark 还原） */
    private List<PmcSupplyPool.Item> items;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getCheckId() { return checkId; }
    public void setCheckId(Long checkId) { this.checkId = checkId; }

    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }

    public Long getProductionOrderId() { return productionOrderId; }
    public void setProductionOrderId(Long productionOrderId) { this.productionOrderId = productionOrderId; }

    public String getProductionOrderNo() { return productionOrderNo; }
    public void setProductionOrderNo(String productionOrderNo) { this.productionOrderNo = productionOrderNo; }

    public Long getMoMaterialId() { return moMaterialId; }
    public void setMoMaterialId(Long moMaterialId) { this.moMaterialId = moMaterialId; }

    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }

    public String getMaterialCode() { return materialCode; }
    public void setMaterialCode(String materialCode) { this.materialCode = materialCode; }

    public String getMaterialName() { return materialName; }
    public void setMaterialName(String materialName) { this.materialName = materialName; }

    public Long getBaseUnitId() { return baseUnitId; }
    public void setBaseUnitId(Long baseUnitId) { this.baseUnitId = baseUnitId; }

    public String getBaseUom() { return baseUom; }
    public void setBaseUom(String baseUom) { this.baseUom = baseUom; }

    public BigDecimal getRequiredQty() { return requiredQty; }
    public void setRequiredQty(BigDecimal requiredQty) { this.requiredQty = requiredQty; }

    public BigDecimal getAllocatedQty() { return allocatedQty; }
    public void setAllocatedQty(BigDecimal allocatedQty) { this.allocatedQty = allocatedQty; }

    public BigDecimal getShortageQty() { return shortageQty; }
    public void setShortageQty(BigDecimal shortageQty) { this.shortageQty = shortageQty; }

    public LocalDate getRequiredDate() { return requiredDate; }
    public void setRequiredDate(LocalDate requiredDate) { this.requiredDate = requiredDate; }

    public String getLineStatus() { return lineStatus; }
    public void setLineStatus(String lineStatus) { this.lineStatus = lineStatus; }

    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }

    public LocalDate getEarliestCoverDate() { return earliestCoverDate; }
    public void setEarliestCoverDate(LocalDate earliestCoverDate) { this.earliestCoverDate = earliestCoverDate; }

    public List<PmcSupplyPool.Item> getItems() { return items; }
    public void setItems(List<PmcSupplyPool.Item> items) { this.items = items; }
}
