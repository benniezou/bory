package com.bory.mes.production.domain.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * 物料消耗口径报表头（BORY-12-0182 首批指标三，只读聚合）。
 * <p>
 * 工单归属以 plan_end_date 落入窗口为准；用料行关联不到未删除工单的行计入
 * unmatchedLineCount，不静默丢。
 */
public class MaterialConsumptionReport
{
    private LocalDate beginDate;

    private LocalDate endDate;

    /** 车间过滤条件（site.id），null 表示全部车间 */
    private Long workshopSiteId;

    /** 按物料聚合的消耗行（按应耗降序，最多 500 行，截断时 truncated=true） */
    private List<MaterialConsumptionLine> rows = new ArrayList<>();

    /** 缺料（应耗未发齐）汇总行，按缺料数量降序 */
    private List<MaterialConsumptionShortageLine> shortageRows = new ArrayList<>();

    private long totalLineCount;

    /** 参与聚合的工单数（去重） */
    private long totalOrderCount;

    private BigDecimal totalRequiredQty = BigDecimal.ZERO;

    private BigDecimal totalIssuedQty = BigDecimal.ZERO;

    private BigDecimal totalReturnedQty = BigDecimal.ZERO;

    private BigDecimal totalExpectedQty = BigDecimal.ZERO;

    private BigDecimal totalVarianceQty = BigDecimal.ZERO;

    /** 整体消耗率；应耗合计 0 时 null */
    private BigDecimal overallConsumptionRate;

    /** 用料行存在但关联不到未删除工单（软删/孤儿）的行数——单列不静默丢 */
    private long unmatchedLineCount;

    /** 孤儿用料行的需求量合计（不并入 totalRequiredQty） */
    private BigDecimal unmatchedRequiredQty = BigDecimal.ZERO;

    /** 无 BOM 用料明细的分母工单数（达成率分母口径工单中无用料行的） */
    private long orderWithoutMaterialCount;

    /** 物料行数超过 500 被截断 */
    private boolean truncated;

    private String note;

    public LocalDate getBeginDate()
    {
        return beginDate;
    }

    public void setBeginDate(LocalDate beginDate)
    {
        this.beginDate = beginDate;
    }

    public LocalDate getEndDate()
    {
        return endDate;
    }

    public void setEndDate(LocalDate endDate)
    {
        this.endDate = endDate;
    }

    public Long getWorkshopSiteId()
    {
        return workshopSiteId;
    }

    public void setWorkshopSiteId(Long workshopSiteId)
    {
        this.workshopSiteId = workshopSiteId;
    }

    public List<MaterialConsumptionLine> getRows()
    {
        return rows;
    }

    public void setRows(List<MaterialConsumptionLine> rows)
    {
        this.rows = rows;
    }

    public List<MaterialConsumptionShortageLine> getShortageRows()
    {
        return shortageRows;
    }

    public void setShortageRows(List<MaterialConsumptionShortageLine> shortageRows)
    {
        this.shortageRows = shortageRows;
    }

    public long getTotalLineCount()
    {
        return totalLineCount;
    }

    public void setTotalLineCount(long totalLineCount)
    {
        this.totalLineCount = totalLineCount;
    }

    public long getTotalOrderCount()
    {
        return totalOrderCount;
    }

    public void setTotalOrderCount(long totalOrderCount)
    {
        this.totalOrderCount = totalOrderCount;
    }

    public BigDecimal getTotalRequiredQty()
    {
        return totalRequiredQty;
    }

    public void setTotalRequiredQty(BigDecimal totalRequiredQty)
    {
        this.totalRequiredQty = totalRequiredQty;
    }

    public BigDecimal getTotalIssuedQty()
    {
        return totalIssuedQty;
    }

    public void setTotalIssuedQty(BigDecimal totalIssuedQty)
    {
        this.totalIssuedQty = totalIssuedQty;
    }

    public BigDecimal getTotalReturnedQty()
    {
        return totalReturnedQty;
    }

    public void setTotalReturnedQty(BigDecimal totalReturnedQty)
    {
        this.totalReturnedQty = totalReturnedQty;
    }

    public BigDecimal getTotalExpectedQty()
    {
        return totalExpectedQty;
    }

    public void setTotalExpectedQty(BigDecimal totalExpectedQty)
    {
        this.totalExpectedQty = totalExpectedQty;
    }

    public BigDecimal getTotalVarianceQty()
    {
        return totalVarianceQty;
    }

    public void setTotalVarianceQty(BigDecimal totalVarianceQty)
    {
        this.totalVarianceQty = totalVarianceQty;
    }

    public BigDecimal getOverallConsumptionRate()
    {
        return overallConsumptionRate;
    }

    public void setOverallConsumptionRate(BigDecimal overallConsumptionRate)
    {
        this.overallConsumptionRate = overallConsumptionRate;
    }

    public long getUnmatchedLineCount()
    {
        return unmatchedLineCount;
    }

    public void setUnmatchedLineCount(long unmatchedLineCount)
    {
        this.unmatchedLineCount = unmatchedLineCount;
    }

    public BigDecimal getUnmatchedRequiredQty()
    {
        return unmatchedRequiredQty;
    }

    public void setUnmatchedRequiredQty(BigDecimal unmatchedRequiredQty)
    {
        this.unmatchedRequiredQty = unmatchedRequiredQty;
    }

    public long getOrderWithoutMaterialCount()
    {
        return orderWithoutMaterialCount;
    }

    public void setOrderWithoutMaterialCount(long orderWithoutMaterialCount)
    {
        this.orderWithoutMaterialCount = orderWithoutMaterialCount;
    }

    public boolean isTruncated()
    {
        return truncated;
    }

    public void setTruncated(boolean truncated)
    {
        this.truncated = truncated;
    }

    public String getNote()
    {
        return note;
    }

    public void setNote(String note)
    {
        this.note = note;
    }
}
