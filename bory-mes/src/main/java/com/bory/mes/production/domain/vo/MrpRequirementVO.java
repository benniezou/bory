package com.bory.mes.production.domain.vo;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * MRP 毛需求行：未结案工单用料行按物料汇总的结果，仅运算内部使用
 *
 * @author bory
 * @date 2026-12-01
 */
public class MrpRequirementVO
{
    /** 来源工单ID（P4b 明细查询回填，旧聚合查询为空） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long moId;

    /** 来源工单号（P4b 明细查询回填，旧聚合查询为空） */
    private String moNo;

    /** 物料ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId;

    /** 物料编码快照 */
    private String materialCode;

    /** 物料名称快照 */
    private String materialName;

    /** 基本单位ID（同一物料取任一非空快照） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long baseUnitId;

    /** 基本单位名称快照 */
    private String baseUom;

    /** 毛需求 = Σ(需求 − 已领 + 已退)，负数按 0 计 */
    private BigDecimal grossReqQty;

    /** 需求日期 = 涉及工单中最早的计划完工日 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate requiredDate;

    /** 涉及工单数（诊断用） */
    private Integer moCount;

    public Long getMoId() { return moId; }
    public void setMoId(Long moId) { this.moId = moId; }

    public String getMoNo() { return moNo; }
    public void setMoNo(String moNo) { this.moNo = moNo; }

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

    public BigDecimal getGrossReqQty() { return grossReqQty; }
    public void setGrossReqQty(BigDecimal grossReqQty) { this.grossReqQty = grossReqQty; }

    public LocalDate getRequiredDate() { return requiredDate; }
    public void setRequiredDate(LocalDate requiredDate) { this.requiredDate = requiredDate; }

    public Integer getMoCount() { return moCount; }
    public void setMoCount(Integer moCount) { this.moCount = moCount; }
}
