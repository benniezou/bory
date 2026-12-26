package com.bory.fms.asset.domain.vo;

import java.math.BigDecimal;
import java.util.List;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 折旧试算结果（纯读，不落库）
 * <p>行数超过 500 时只返回前 500 行明细，完整汇总仍基于全部合格资产，
 * 并置 truncated = true 供前端提示。</p>
 *
 * @author bory
 * @date 2026-12-04
 */
public class AssetDepreciationPreviewVO
{
    private String periodMonth;

    /** 候选资产总数（已按报废/折旧方法/寿命/启用日期过滤） */
    private Integer assetTotal;

    /** 本期应计提资产数 */
    private Integer eligibleCount;

    /** 本期跳过资产数 */
    private Integer skipCount;

    /** 本期折旧合计 */
    private BigDecimal totalAmount;

    /** 明细是否被截断（合格数超过明细上限） */
    private Boolean truncated;

    private List<Line> lines;

    public String getPeriodMonth() { return periodMonth; }
    public void setPeriodMonth(String periodMonth) { this.periodMonth = periodMonth; }
    public Integer getAssetTotal() { return assetTotal; }
    public void setAssetTotal(Integer assetTotal) { this.assetTotal = assetTotal; }
    public Integer getEligibleCount() { return eligibleCount; }
    public void setEligibleCount(Integer eligibleCount) { this.eligibleCount = eligibleCount; }
    public Integer getSkipCount() { return skipCount; }
    public void setSkipCount(Integer skipCount) { this.skipCount = skipCount; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }
    public Boolean getTruncated() { return truncated; }
    public void setTruncated(Boolean truncated) { this.truncated = truncated; }
    public List<Line> getLines() { return lines; }
    public void setLines(List<Line> lines) { this.lines = lines; }

    /** 试算明细行：金额口径与正式计提明细一致 */
    public static class Line
    {
        @JsonSerialize(using = ToStringSerializer.class)
        private Long assetId;
        private String assetCode;
        private String assetName;
        private String assetCategory;
        private BigDecimal originalValue;
        private BigDecimal accumulatedBefore;
        private BigDecimal monthAmount;
        private BigDecimal accumulatedAfter;
        private BigDecimal netValueAfter;

        public Long getAssetId() { return assetId; }
        public void setAssetId(Long assetId) { this.assetId = assetId; }
        public String getAssetCode() { return assetCode; }
        public void setAssetCode(String assetCode) { this.assetCode = assetCode; }
        public String getAssetName() { return assetName; }
        public void setAssetName(String assetName) { this.assetName = assetName; }
        public String getAssetCategory() { return assetCategory; }
        public void setAssetCategory(String assetCategory) { this.assetCategory = assetCategory; }
        public BigDecimal getOriginalValue() { return originalValue; }
        public void setOriginalValue(BigDecimal originalValue) { this.originalValue = originalValue; }
        public BigDecimal getAccumulatedBefore() { return accumulatedBefore; }
        public void setAccumulatedBefore(BigDecimal accumulatedBefore) { this.accumulatedBefore = accumulatedBefore; }
        public BigDecimal getMonthAmount() { return monthAmount; }
        public void setMonthAmount(BigDecimal monthAmount) { this.monthAmount = monthAmount; }
        public BigDecimal getAccumulatedAfter() { return accumulatedAfter; }
        public void setAccumulatedAfter(BigDecimal accumulatedAfter) { this.accumulatedAfter = accumulatedAfter; }
        public BigDecimal getNetValueAfter() { return netValueAfter; }
        public void setNetValueAfter(BigDecimal netValueAfter) { this.netValueAfter = netValueAfter; }
    }
}
