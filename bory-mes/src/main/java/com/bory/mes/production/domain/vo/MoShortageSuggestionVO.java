package com.bory.mes.production.domain.vo;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 工单下达缺口采购建议快照
 * <p>
 * 字段与 JSON 结构与 bory-pmc 的 MrpPurchaseSuggestion 对齐，供工单下达结果返回前端；
 * 跨模块只读快照，不承载持久化职责。
 * </p>
 *
 * @author bory
 * @date 2026-12-16
 */
public class MoShortageSuggestionVO
{
    /** 主键ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 建议单号（MRP-YYYYMM-XXXXX） */
    private String suggestionNo;

    /** 来源工单ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sourceMoId;

    /** 来源工单号快照 */
    private String sourceMoNo;

    /** 来源运算批次ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long planRunId;

    /** 缺料物料ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId;

    /** 物料编码快照 */
    private String materialCode;

    /** 物料名称快照 */
    private String materialName;

    /** 基本单位ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long baseUnitId;

    /** 基本单位名称快照 */
    private String baseUom;

    /** 毛需求数量 */
    private BigDecimal grossReqQty;

    /** 运算时的可用库存数量 */
    private BigDecimal availableStockQty;

    /** 净缺口数量（建议采购量） */
    private BigDecimal shortageQty;

    /** 需求日期（取最早工单的计划完工日） */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate requiredDate;

    /** 建议状态（OPEN/CONVERTED/IGNORED） */
    private String status;

    /** 转生成的采购申请ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long requisitionId;

    /** 转生成的采购申请单号 */
    private String requisitionNo;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getSuggestionNo() { return suggestionNo; }
    public void setSuggestionNo(String suggestionNo) { this.suggestionNo = suggestionNo; }

    public Long getSourceMoId() { return sourceMoId; }
    public void setSourceMoId(Long sourceMoId) { this.sourceMoId = sourceMoId; }

    public String getSourceMoNo() { return sourceMoNo; }
    public void setSourceMoNo(String sourceMoNo) { this.sourceMoNo = sourceMoNo; }

    public Long getPlanRunId() { return planRunId; }
    public void setPlanRunId(Long planRunId) { this.planRunId = planRunId; }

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

    public BigDecimal getAvailableStockQty() { return availableStockQty; }
    public void setAvailableStockQty(BigDecimal availableStockQty) { this.availableStockQty = availableStockQty; }

    public BigDecimal getShortageQty() { return shortageQty; }
    public void setShortageQty(BigDecimal shortageQty) { this.shortageQty = shortageQty; }

    public LocalDate getRequiredDate() { return requiredDate; }
    public void setRequiredDate(LocalDate requiredDate) { this.requiredDate = requiredDate; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Long getRequisitionId() { return requisitionId; }
    public void setRequisitionId(Long requisitionId) { this.requisitionId = requisitionId; }

    public String getRequisitionNo() { return requisitionNo; }
    public void setRequisitionNo(String requisitionNo) { this.requisitionNo = requisitionNo; }
}
