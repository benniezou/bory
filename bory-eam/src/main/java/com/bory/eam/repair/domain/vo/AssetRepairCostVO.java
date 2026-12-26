package com.bory.eam.repair.domain.vo;

import java.math.BigDecimal;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 维修工单费用视图：完结快照 + 实时备件成本（design §4.10）
 * <p>
 * 完结后仓管仍可能补过账已生成的领料草稿，因此 {@code currentPartCost} 可能大于完结快照里的
 * {@code partCost}，{@code delta} 就是这个差异，供前端提示「有 N 元备件成本未计入完结快照」。
 * 未完结（或无法修复）时三个快照字段（partCost / totalCost / delta）为 null，前端按「尚未完结」展示。
 * </p>
 *
 * @author bory
 * @date 2026-12-04
 */
public class AssetRepairCostVO
{
    /** 工单ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long repairId;

    /** 工单状态 */
    private String repairStatus;

    /** 完结快照：人工/外包等非备件费用 */
    private BigDecimal otherCost;

    /** 完结快照：备件成本（= totalCost - otherCost，只含完结时点已过账部分） */
    private BigDecimal partCost;

    /** 完结快照：总成本（md_equipment_repair.repair_cost 原值） */
    private BigDecimal totalCost;

    /** 实时备件成本（含完结后补过账的部分；未完结也可看） */
    private BigDecimal currentPartCost;

    /** 完结后补领差异 = currentPartCost - partCost；未完结为 null */
    private BigDecimal delta;

    public Long getRepairId() { return repairId; }
    public void setRepairId(Long repairId) { this.repairId = repairId; }

    public String getRepairStatus() { return repairStatus; }
    public void setRepairStatus(String repairStatus) { this.repairStatus = repairStatus; }

    public BigDecimal getOtherCost() { return otherCost; }
    public void setOtherCost(BigDecimal otherCost) { this.otherCost = otherCost; }

    public BigDecimal getPartCost() { return partCost; }
    public void setPartCost(BigDecimal partCost) { this.partCost = partCost; }

    public BigDecimal getTotalCost() { return totalCost; }
    public void setTotalCost(BigDecimal totalCost) { this.totalCost = totalCost; }

    public BigDecimal getCurrentPartCost() { return currentPartCost; }
    public void setCurrentPartCost(BigDecimal currentPartCost) { this.currentPartCost = currentPartCost; }

    public BigDecimal getDelta() { return delta; }
    public void setDelta(BigDecimal delta) { this.delta = delta; }
}
