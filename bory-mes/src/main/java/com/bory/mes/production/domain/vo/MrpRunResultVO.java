package com.bory.mes.production.domain.vo;

import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * MRP 全量净需求运算结果
 *
 * @author bory
 * @date 2026-12-01
 */
public class MrpRunResultVO
{
    /** 运算时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime runTime;

    /** 参与运算的未结案工单数 */
    private int moCount;

    /** 汇总出的需求物料数 */
    private int materialCount;

    /** 存在净缺口的物料数 */
    private int shortageMaterialCount;

    /** 本次新增建议单数（= shortageMaterialCount，一物料一条） */
    private int createdCount;

    /** 本次产出的 MRP 生产建议数（制造件逐行） */
    private int productionSuggestionCount;

    /** 运算耗时（毫秒） */
    private long costMillis;

    public LocalDateTime getRunTime() { return runTime; }
    public void setRunTime(LocalDateTime runTime) { this.runTime = runTime; }

    public int getMoCount() { return moCount; }
    public void setMoCount(int moCount) { this.moCount = moCount; }

    public int getMaterialCount() { return materialCount; }
    public void setMaterialCount(int materialCount) { this.materialCount = materialCount; }

    public int getShortageMaterialCount() { return shortageMaterialCount; }
    public void setShortageMaterialCount(int shortageMaterialCount) { this.shortageMaterialCount = shortageMaterialCount; }

    public int getCreatedCount() { return createdCount; }
    public void setCreatedCount(int createdCount) { this.createdCount = createdCount; }

    public int getProductionSuggestionCount() { return productionSuggestionCount; }
    public void setProductionSuggestionCount(int productionSuggestionCount) { this.productionSuggestionCount = productionSuggestionCount; }

    public long getCostMillis() { return costMillis; }
    public void setCostMillis(long costMillis) { this.costMillis = costMillis; }
}
