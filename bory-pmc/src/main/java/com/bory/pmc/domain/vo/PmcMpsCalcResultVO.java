package com.bory.pmc.domain.vo;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * PMC MPS 净需求运算结果（一次运算的账目摘要，不落库）
 * <p>
 * 三合计（毛需求 / 可用供应 / 净需求）与生成的行数据完全一致，取自内存累加而非二次 SQL 汇总，
 * 避免「页面显示合计」与「行快照」两套来源。skippedDemandLineCount 与 lineStatusUpdatedCount
 * 是排障字段：前者说明有多少需求行因缺物料/数量/交期被跳过，后者说明本轮改了多少行的
 * 需求行状态，运算后对不上账时先看这两个数。
 * </p>
 * <p>
 * Jackson 3 包名（tools.jackson）——Long 主键必须用这套 ToStringSerializer，
 * 写 com.fasterxml 版本不报错但对 Long 无效。日期用 com.fasterxml 的 JsonFormat。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
public class PmcMpsCalcResultVO
{
    /** 计划ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long planId;

    /** 计划号 */
    private String planNo;

    /** 期间类型（字典 erp_pmc_mps_period_type） */
    private String periodType;

    /** 展望期开始 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate horizonStart;

    /** 展望期结束 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate horizonEnd;

    /** 参与运算的物料数 */
    private Integer materialCount;

    /** 生成的 MPS 明细行数 */
    private Integer lineCount;

    /** 切分出的期间数（WEEK 或 MONTH 连续期间，已裁剪到展望期） */
    private Integer periodCount;

    /** 毛需求合计 */
    private BigDecimal grossDemandQtyTotal;

    /** 可用供应合计（各期实际吃到的量之和，晚到供应不计） */
    private BigDecimal supplyQtyTotal;

    /** 净需求合计 */
    private BigDecimal netQtyTotal;

    /** 计划生产量合计（默认 = 净需求） */
    private BigDecimal planQtyTotal;

    /** 参与运算的有效需求明细行数 */
    private Integer demandLineCount;

    /** 被跳过的需求明细行数（缺物料ID / 需求数量 ≤ 0 / 缺需求交期） */
    private Integer skippedDemandLineCount;

    /** 写入的 pegging 关系行数 */
    private Integer peggingCount;

    /** 由 OPEN 改为 PARTIAL/PLANNED 的需求明细行数 */
    private Integer lineStatusUpdatedCount;

    /** 本计划本轮清理掉的旧行数（首次运算为 0） */
    private Integer replacedLineCount;

    public Long getPlanId() { return planId; }
    public void setPlanId(Long planId) { this.planId = planId; }

    public String getPlanNo() { return planNo; }
    public void setPlanNo(String planNo) { this.planNo = planNo; }

    public String getPeriodType() { return periodType; }
    public void setPeriodType(String periodType) { this.periodType = periodType; }

    public LocalDate getHorizonStart() { return horizonStart; }
    public void setHorizonStart(LocalDate horizonStart) { this.horizonStart = horizonStart; }

    public LocalDate getHorizonEnd() { return horizonEnd; }
    public void setHorizonEnd(LocalDate horizonEnd) { this.horizonEnd = horizonEnd; }

    public Integer getMaterialCount() { return materialCount; }
    public void setMaterialCount(Integer materialCount) { this.materialCount = materialCount; }

    public Integer getLineCount() { return lineCount; }
    public void setLineCount(Integer lineCount) { this.lineCount = lineCount; }

    public Integer getPeriodCount() { return periodCount; }
    public void setPeriodCount(Integer periodCount) { this.periodCount = periodCount; }

    public BigDecimal getGrossDemandQtyTotal() { return grossDemandQtyTotal; }
    public void setGrossDemandQtyTotal(BigDecimal grossDemandQtyTotal) { this.grossDemandQtyTotal = grossDemandQtyTotal; }

    public BigDecimal getSupplyQtyTotal() { return supplyQtyTotal; }
    public void setSupplyQtyTotal(BigDecimal supplyQtyTotal) { this.supplyQtyTotal = supplyQtyTotal; }

    public BigDecimal getNetQtyTotal() { return netQtyTotal; }
    public void setNetQtyTotal(BigDecimal netQtyTotal) { this.netQtyTotal = netQtyTotal; }

    public BigDecimal getPlanQtyTotal() { return planQtyTotal; }
    public void setPlanQtyTotal(BigDecimal planQtyTotal) { this.planQtyTotal = planQtyTotal; }

    public Integer getDemandLineCount() { return demandLineCount; }
    public void setDemandLineCount(Integer demandLineCount) { this.demandLineCount = demandLineCount; }

    public Integer getSkippedDemandLineCount() { return skippedDemandLineCount; }
    public void setSkippedDemandLineCount(Integer skippedDemandLineCount) { this.skippedDemandLineCount = skippedDemandLineCount; }

    public Integer getPeggingCount() { return peggingCount; }
    public void setPeggingCount(Integer peggingCount) { this.peggingCount = peggingCount; }

    public Integer getLineStatusUpdatedCount() { return lineStatusUpdatedCount; }
    public void setLineStatusUpdatedCount(Integer lineStatusUpdatedCount) { this.lineStatusUpdatedCount = lineStatusUpdatedCount; }

    public Integer getReplacedLineCount() { return replacedLineCount; }
    public void setReplacedLineCount(Integer replacedLineCount) { this.replacedLineCount = replacedLineCount; }
}
