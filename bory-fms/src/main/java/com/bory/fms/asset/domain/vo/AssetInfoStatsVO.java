package com.bory.fms.asset.domain.vo;

import java.math.BigDecimal;

/**
 * 资产统计视图（design §6：资产总数/在用/维修中/净值合计）
 * <p>
 * 四个口径都只统计未逻辑删除的资产；totalCount 含已报废（报废是状态不是删除），
 * netValueTotal 排除已报废（报废资产净值不再计入在册资产净值）。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
public class AssetInfoStatsVO
{
    /** 资产总数（含已报废） */
    private long totalCount;

    /** 在用数量 */
    private long inUseCount;

    /** 维修中数量 */
    private long repairingCount;

    /** 净值合计（排除已报废） */
    private BigDecimal netValueTotal;

    public long getTotalCount() { return totalCount; }
    public void setTotalCount(long totalCount) { this.totalCount = totalCount; }

    public long getInUseCount() { return inUseCount; }
    public void setInUseCount(long inUseCount) { this.inUseCount = inUseCount; }

    public long getRepairingCount() { return repairingCount; }
    public void setRepairingCount(long repairingCount) { this.repairingCount = repairingCount; }

    public BigDecimal getNetValueTotal() { return netValueTotal; }
    public void setNetValueTotal(BigDecimal netValueTotal) { this.netValueTotal = netValueTotal; }
}
