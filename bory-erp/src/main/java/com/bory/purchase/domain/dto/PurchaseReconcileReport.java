package com.bory.purchase.domain.dto;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 采购收货链路对账报告（BORY-12-0081，只读）。
 * <p>
 * 差额恒等式（到货口径）：gapTotal = sumArrival - sumPoReceived
 * = gapUnlinkedArrival（未挂接 po_item 的收货明细）+ gapLinked（挂接部分），
 * 其中 gapLinked = gapBasis（到货-合格口径差，legacy 订单行的 received_qty
 * 记录的是合格量而非到货量）+ gapQualifiedLegacy + gapQualifiedApp
 * （合格口径下迁移批次/新系统批次各自的净残余差）。
 * <p>
 * 告警语义：newDriftAlert = 新系统批次（create_by != 'CNERP'）出现任一
 * 行级差异。2026-12 审计实测差异行 100% 属 CNERP 迁移批次（23,368 行，
 * 到货口径净差 160,024,374.216 + 未挂接 572,426），存量修复口径待业务裁定
 * （方案 A：按 legacy 收货重述 received_qty；方案 B：保留 legacy 计数、
 * 以合格量口径对账并冻结相关收货审核），本任务只负责哨兵与差异追溯。
 */
public class PurchaseReconcileReport
{
    private BigDecimal tolerance;

    /** Σ purchase_order_item.received_qty */
    private BigDecimal sumPoReceived;

    /** 有效收货单明细 Σ arrival_qty（含未挂接行） */
    private BigDecimal sumArrival;

    /** 有效收货单明细 Σ qualified_qty（含未挂接行） */
    private BigDecimal sumQualified;

    private long unlinkedReceiptItems;

    private BigDecimal unlinkedArrival;

    private BigDecimal unlinkedQualified;

    /** sumArrival - sumPoReceived（审计前提句口径的总差） */
    private BigDecimal gapTotal;

    /** gapTotal - unlinkedArrival（已挂接部分造成的差） */
    private BigDecimal gapLinked;

    /** 挂接明细 (arrival - qualified) 合计：口径差（合格量 vs 到货量） */
    private BigDecimal gapBasis;

    /** LEGACY 批次（create_by='CNERP'）到货口径差异行数 */
    private long legacyArrivalMismatchLines;

    /** LEGACY 批次合格口径残余差异行数 */
    private long legacyQualifiedMismatchLines;

    /** LEGACY 批次合格口径净残余差（Σ qualified_sum - received） */
    private BigDecimal legacyGapQualified;

    /** LEGACY 批次中来自头 po_id 为 NULL 收货单的挂接到货量 */
    private BigDecimal legacyOrphanArrival;

    /** LEGACY 批次中跨单挂接（收货单头指向其他订单）的到货量 */
    private BigDecimal legacyCrossArrival;

    private long appArrivalMismatchLines;

    private long appQualifiedMismatchLines;

    private BigDecimal appGapArrival;

    private BigDecimal appGapQualified;

    /** 新系统批次出现任一差异即为 true（存量 legacy 差异不触发） */
    private boolean newDriftAlert;

    /** 差异行样本（两口径任一超容差，按到货口径绝对差降序） */
    private List<PurchaseReconcileLine> mismatchSample = new ArrayList<>();

    /** 未挂接/悬空挂接收货明细样本 */
    private List<Map<String, Object>> unlinkedSample = new ArrayList<>();

    public BigDecimal getTolerance()
    {
        return tolerance;
    }

    public void setTolerance(BigDecimal tolerance)
    {
        this.tolerance = tolerance;
    }

    public BigDecimal getSumPoReceived()
    {
        return sumPoReceived;
    }

    public void setSumPoReceived(BigDecimal sumPoReceived)
    {
        this.sumPoReceived = sumPoReceived;
    }

    public BigDecimal getSumArrival()
    {
        return sumArrival;
    }

    public void setSumArrival(BigDecimal sumArrival)
    {
        this.sumArrival = sumArrival;
    }

    public BigDecimal getSumQualified()
    {
        return sumQualified;
    }

    public void setSumQualified(BigDecimal sumQualified)
    {
        this.sumQualified = sumQualified;
    }

    public long getUnlinkedReceiptItems()
    {
        return unlinkedReceiptItems;
    }

    public void setUnlinkedReceiptItems(long unlinkedReceiptItems)
    {
        this.unlinkedReceiptItems = unlinkedReceiptItems;
    }

    public BigDecimal getUnlinkedArrival()
    {
        return unlinkedArrival;
    }

    public void setUnlinkedArrival(BigDecimal unlinkedArrival)
    {
        this.unlinkedArrival = unlinkedArrival;
    }

    public BigDecimal getUnlinkedQualified()
    {
        return unlinkedQualified;
    }

    public void setUnlinkedQualified(BigDecimal unlinkedQualified)
    {
        this.unlinkedQualified = unlinkedQualified;
    }

    public BigDecimal getGapTotal()
    {
        return gapTotal;
    }

    public void setGapTotal(BigDecimal gapTotal)
    {
        this.gapTotal = gapTotal;
    }

    public BigDecimal getGapLinked()
    {
        return gapLinked;
    }

    public void setGapLinked(BigDecimal gapLinked)
    {
        this.gapLinked = gapLinked;
    }

    public BigDecimal getGapBasis()
    {
        return gapBasis;
    }

    public void setGapBasis(BigDecimal gapBasis)
    {
        this.gapBasis = gapBasis;
    }

    public long getLegacyArrivalMismatchLines()
    {
        return legacyArrivalMismatchLines;
    }

    public void setLegacyArrivalMismatchLines(long legacyArrivalMismatchLines)
    {
        this.legacyArrivalMismatchLines = legacyArrivalMismatchLines;
    }

    public long getLegacyQualifiedMismatchLines()
    {
        return legacyQualifiedMismatchLines;
    }

    public void setLegacyQualifiedMismatchLines(long legacyQualifiedMismatchLines)
    {
        this.legacyQualifiedMismatchLines = legacyQualifiedMismatchLines;
    }

    public BigDecimal getLegacyGapQualified()
    {
        return legacyGapQualified;
    }

    public void setLegacyGapQualified(BigDecimal legacyGapQualified)
    {
        this.legacyGapQualified = legacyGapQualified;
    }

    public BigDecimal getLegacyOrphanArrival()
    {
        return legacyOrphanArrival;
    }

    public void setLegacyOrphanArrival(BigDecimal legacyOrphanArrival)
    {
        this.legacyOrphanArrival = legacyOrphanArrival;
    }

    public BigDecimal getLegacyCrossArrival()
    {
        return legacyCrossArrival;
    }

    public void setLegacyCrossArrival(BigDecimal legacyCrossArrival)
    {
        this.legacyCrossArrival = legacyCrossArrival;
    }

    public long getAppArrivalMismatchLines()
    {
        return appArrivalMismatchLines;
    }

    public void setAppArrivalMismatchLines(long appArrivalMismatchLines)
    {
        this.appArrivalMismatchLines = appArrivalMismatchLines;
    }

    public long getAppQualifiedMismatchLines()
    {
        return appQualifiedMismatchLines;
    }

    public void setAppQualifiedMismatchLines(long appQualifiedMismatchLines)
    {
        this.appQualifiedMismatchLines = appQualifiedMismatchLines;
    }

    public BigDecimal getAppGapArrival()
    {
        return appGapArrival;
    }

    public void setAppGapArrival(BigDecimal appGapArrival)
    {
        this.appGapArrival = appGapArrival;
    }

    public BigDecimal getAppGapQualified()
    {
        return appGapQualified;
    }

    public void setAppGapQualified(BigDecimal appGapQualified)
    {
        this.appGapQualified = appGapQualified;
    }

    public boolean isNewDriftAlert()
    {
        return newDriftAlert;
    }

    public void setNewDriftAlert(boolean newDriftAlert)
    {
        this.newDriftAlert = newDriftAlert;
    }

    public List<PurchaseReconcileLine> getMismatchSample()
    {
        return mismatchSample;
    }

    public void setMismatchSample(List<PurchaseReconcileLine> mismatchSample)
    {
        this.mismatchSample = mismatchSample;
    }

    public List<Map<String, Object>> getUnlinkedSample()
    {
        return unlinkedSample;
    }

    public void setUnlinkedSample(List<Map<String, Object>> unlinkedSample)
    {
        this.unlinkedSample = unlinkedSample;
    }
}
