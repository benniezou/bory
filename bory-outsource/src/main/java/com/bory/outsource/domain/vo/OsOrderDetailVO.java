package com.bory.outsource.domain.vo;

import java.math.BigDecimal;
import java.util.List;

import com.bory.outsource.domain.OsOrder;
import com.bory.outsource.domain.OsOrderChange;
import com.bory.outsource.domain.OsOrderDetail;
import com.bory.outsource.domain.OsOrderMaterial;
import com.bory.outsource.domain.OsOrderMold;
import com.bory.outsource.domain.OsOrderOperation;

/**
 * 委外订单聚合详情：订单头 + 明细 + 工序 + 用料 + 模具 + 变更 + 发料/收货/质检汇总。
 * <p>明细、工序、用料、模具同时挂在根节点，前端 Tab 直接消费；</p>
 * <p>发料/收货/质检汇总用于详情页展示与后续单据带出，均为只读派生值。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
public class OsOrderDetailVO
{
    /** 订单头 */
    private OsOrder order;

    /** 明细行 */
    private List<OsOrderDetail> details;

    /** 工序行（flat，orderDetailId 关联明细） */
    private List<OsOrderOperation> operations;

    /** 用料行（flat，orderDetailId 关联明细） */
    private List<OsOrderMaterial> materials;

    /** 模具行（flat，orderDetailId 可空） */
    private List<OsOrderMold> molds;

    /** 变更记录 */
    private List<OsOrderChange> changes;

    /** 已确认发料单数 */
    private int issueDocCount;

    /** 已确认收货单数 */
    private int receiptDocCount;

    /** 待判定质检记录数 */
    private int pendingQcCount;

    /** 本厂供料累计已发量 */
    private BigDecimal totalIssuedQty;

    /** 累计收货量 */
    private BigDecimal totalReceivedQty;

    /** 累计合格量 */
    private BigDecimal totalQualifiedQty;

    /** 累计不良量 */
    private BigDecimal totalRejectedQty;

    /** 累计报废量 */
    private BigDecimal totalScrapQty;

    public OsOrder getOrder()
    {
        return order;
    }

    public void setOrder(OsOrder order)
    {
        this.order = order;
    }

    public List<OsOrderDetail> getDetails()
    {
        return details;
    }

    public void setDetails(List<OsOrderDetail> details)
    {
        this.details = details;
    }

    public List<OsOrderOperation> getOperations()
    {
        return operations;
    }

    public void setOperations(List<OsOrderOperation> operations)
    {
        this.operations = operations;
    }

    public List<OsOrderMaterial> getMaterials()
    {
        return materials;
    }

    public void setMaterials(List<OsOrderMaterial> materials)
    {
        this.materials = materials;
    }

    public List<OsOrderMold> getMolds()
    {
        return molds;
    }

    public void setMolds(List<OsOrderMold> molds)
    {
        this.molds = molds;
    }

    public List<OsOrderChange> getChanges()
    {
        return changes;
    }

    public void setChanges(List<OsOrderChange> changes)
    {
        this.changes = changes;
    }

    public int getIssueDocCount()
    {
        return issueDocCount;
    }

    public void setIssueDocCount(int issueDocCount)
    {
        this.issueDocCount = issueDocCount;
    }

    public int getReceiptDocCount()
    {
        return receiptDocCount;
    }

    public void setReceiptDocCount(int receiptDocCount)
    {
        this.receiptDocCount = receiptDocCount;
    }

    public int getPendingQcCount()
    {
        return pendingQcCount;
    }

    public void setPendingQcCount(int pendingQcCount)
    {
        this.pendingQcCount = pendingQcCount;
    }

    public BigDecimal getTotalIssuedQty()
    {
        return totalIssuedQty;
    }

    public void setTotalIssuedQty(BigDecimal totalIssuedQty)
    {
        this.totalIssuedQty = totalIssuedQty;
    }

    public BigDecimal getTotalReceivedQty()
    {
        return totalReceivedQty;
    }

    public void setTotalReceivedQty(BigDecimal totalReceivedQty)
    {
        this.totalReceivedQty = totalReceivedQty;
    }

    public BigDecimal getTotalQualifiedQty()
    {
        return totalQualifiedQty;
    }

    public void setTotalQualifiedQty(BigDecimal totalQualifiedQty)
    {
        this.totalQualifiedQty = totalQualifiedQty;
    }

    public BigDecimal getTotalRejectedQty()
    {
        return totalRejectedQty;
    }

    public void setTotalRejectedQty(BigDecimal totalRejectedQty)
    {
        this.totalRejectedQty = totalRejectedQty;
    }

    public BigDecimal getTotalScrapQty()
    {
        return totalScrapQty;
    }

    public void setTotalScrapQty(BigDecimal totalScrapQty)
    {
        this.totalScrapQty = totalScrapQty;
    }
}
