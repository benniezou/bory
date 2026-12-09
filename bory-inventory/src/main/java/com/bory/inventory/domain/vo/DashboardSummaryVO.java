package com.bory.inventory.domain.vo;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 库存工作台汇总
 * <p>
 * 数量口径全部来自 inv_balance 即时余额；待办与预警为计数类指标；
 * recentTransactions 只取最近 10 条流水，用于工作台列表。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
public class DashboardSummaryVO
{
    /** 有库存的物料数（SKU） */
    private Long materialSkuCount;

    /** 在库总量 */
    private BigDecimal totalOnHandQty;

    /** 可用总量 */
    private BigDecimal availableQty;

    /** 待检数量 */
    private BigDecimal iqcPendingQty;

    /** 不合格数量 */
    private BigDecimal rejectedQty;

    /** 冻结数量 */
    private BigDecimal holdQty;

    /** 报废数量 */
    private BigDecimal scrapQty;

    /** 待办单据总数 */
    private Long pendingDocCount;

    /** 未过账入库单数 */
    private Long pendingReceiptCount;

    /** 有待检库存的行数 */
    private Long pendingIqcCount;

    /** 移库待办数（V1 未启用，固定 0） */
    private Long pendingTransferCount;

    /** 预警数：15 天内到期批次 */
    private Long warningCount;

    /** 最近过账流水 */
    private List<Map<String, Object>> recentTransactions;

    public Long getMaterialSkuCount() { return materialSkuCount; }
    public void setMaterialSkuCount(Long materialSkuCount) { this.materialSkuCount = materialSkuCount; }

    public BigDecimal getTotalOnHandQty() { return totalOnHandQty; }
    public void setTotalOnHandQty(BigDecimal totalOnHandQty) { this.totalOnHandQty = totalOnHandQty; }

    public BigDecimal getAvailableQty() { return availableQty; }
    public void setAvailableQty(BigDecimal availableQty) { this.availableQty = availableQty; }

    public BigDecimal getIqcPendingQty() { return iqcPendingQty; }
    public void setIqcPendingQty(BigDecimal iqcPendingQty) { this.iqcPendingQty = iqcPendingQty; }

    public BigDecimal getRejectedQty() { return rejectedQty; }
    public void setRejectedQty(BigDecimal rejectedQty) { this.rejectedQty = rejectedQty; }

    public BigDecimal getHoldQty() { return holdQty; }
    public void setHoldQty(BigDecimal holdQty) { this.holdQty = holdQty; }

    public BigDecimal getScrapQty() { return scrapQty; }
    public void setScrapQty(BigDecimal scrapQty) { this.scrapQty = scrapQty; }

    public Long getPendingDocCount() { return pendingDocCount; }
    public void setPendingDocCount(Long pendingDocCount) { this.pendingDocCount = pendingDocCount; }

    public Long getPendingReceiptCount() { return pendingReceiptCount; }
    public void setPendingReceiptCount(Long pendingReceiptCount) { this.pendingReceiptCount = pendingReceiptCount; }

    public Long getPendingIqcCount() { return pendingIqcCount; }
    public void setPendingIqcCount(Long pendingIqcCount) { this.pendingIqcCount = pendingIqcCount; }

    public Long getPendingTransferCount() { return pendingTransferCount; }
    public void setPendingTransferCount(Long pendingTransferCount) { this.pendingTransferCount = pendingTransferCount; }

    public Long getWarningCount() { return warningCount; }
    public void setWarningCount(Long warningCount) { this.warningCount = warningCount; }

    public List<Map<String, Object>> getRecentTransactions() { return recentTransactions; }
    public void setRecentTransactions(List<Map<String, Object>> recentTransactions) { this.recentTransactions = recentTransactions; }
}
