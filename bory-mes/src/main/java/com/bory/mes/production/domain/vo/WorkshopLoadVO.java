package com.bory.mes.production.domain.vo;

import java.math.BigDecimal;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 车间负荷汇总（按生产车间分组）
 *
 * @author bory
 * @date 2026-12-01
 */
public class WorkshopLoadVO
{
    /** 车间地点ID（site.id），未指定车间时为 null */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long workshopSiteId;

    /** 车间编码快照 */
    private String workshopSiteCode;

    /** 车间名称快照 */
    private String workshopSiteName;

    /** 工单总数（不含已删除） */
    private Integer moCount;

    /** 在制工单数（RELEASED/IN_PROGRESS/PARTIAL_COMPLETED/PAUSED） */
    private Integer openMoCount;

    /** 计划数量合计 */
    private BigDecimal planQty;

    /** 完工合格数量合计 */
    private BigDecimal completedQty;

    /** 报废数量合计 */
    private BigDecimal scrapQty;

    /** 完成率（%），= 完工 / 计划 × 100，2 位小数 */
    private BigDecimal finishRate;

    public Long getWorkshopSiteId() { return workshopSiteId; }
    public void setWorkshopSiteId(Long workshopSiteId) { this.workshopSiteId = workshopSiteId; }

    public String getWorkshopSiteCode() { return workshopSiteCode; }
    public void setWorkshopSiteCode(String workshopSiteCode) { this.workshopSiteCode = workshopSiteCode; }

    public String getWorkshopSiteName() { return workshopSiteName; }
    public void setWorkshopSiteName(String workshopSiteName) { this.workshopSiteName = workshopSiteName; }

    public Integer getMoCount() { return moCount; }
    public void setMoCount(Integer moCount) { this.moCount = moCount; }

    public Integer getOpenMoCount() { return openMoCount; }
    public void setOpenMoCount(Integer openMoCount) { this.openMoCount = openMoCount; }

    public BigDecimal getPlanQty() { return planQty; }
    public void setPlanQty(BigDecimal planQty) { this.planQty = planQty; }

    public BigDecimal getCompletedQty() { return completedQty; }
    public void setCompletedQty(BigDecimal completedQty) { this.completedQty = completedQty; }

    public BigDecimal getScrapQty() { return scrapQty; }
    public void setScrapQty(BigDecimal scrapQty) { this.scrapQty = scrapQty; }

    public BigDecimal getFinishRate() { return finishRate; }
    public void setFinishRate(BigDecimal finishRate) { this.finishRate = finishRate; }
}
