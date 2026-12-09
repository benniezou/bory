package com.bory.pmc.domain.vo;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * MRP 缺料按物料汇总行（只读，来源 mrp_shortage）
 * <p>
 * PMC 的缺料视图直接复用 MRP 运算结果，不另建缺料表：一张需求单在 PMC 里
 * 看到的是「哪个物料缺多少、最早哪天要」，明细仍回 MRP 批次页查看。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
public class PmcShortageSumVO
{
    /** 物料ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId;

    /** 物料编码 */
    private String materialCode;

    /** 物料名称 */
    private String materialName;

    /** 基本单位名称 */
    private String baseUom;

    /** 缺料数量合计 */
    private BigDecimal shortageQty;

    /** 最早需求日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate earliestRequiredDate;

    /** 汇总来源行数 */
    private Integer lineCount;

    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }

    public String getMaterialCode() { return materialCode; }
    public void setMaterialCode(String materialCode) { this.materialCode = materialCode; }

    public String getMaterialName() { return materialName; }
    public void setMaterialName(String materialName) { this.materialName = materialName; }

    public String getBaseUom() { return baseUom; }
    public void setBaseUom(String baseUom) { this.baseUom = baseUom; }

    public BigDecimal getShortageQty() { return shortageQty; }
    public void setShortageQty(BigDecimal shortageQty) { this.shortageQty = shortageQty; }

    public LocalDate getEarliestRequiredDate() { return earliestRequiredDate; }
    public void setEarliestRequiredDate(LocalDate earliestRequiredDate) { this.earliestRequiredDate = earliestRequiredDate; }

    public Integer getLineCount() { return lineCount; }
    public void setLineCount(Integer lineCount) { this.lineCount = lineCount; }
}
