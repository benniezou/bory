package com.bory.purchase.domain.dto;

import java.math.BigDecimal;

/**
 * 采购收货链路对账·行级差异样本（BORY-12-0081）。
 * <p>
 * receivedQty 为订单行累计收货（purchase_order_item.received_qty，迁移行为
 * CNERP 遗留的合格量口径计数）；arrivalSum/qualifiedSum 为该订单行挂接的
 * 有效收货明细到货/合格合计；orphanArrivalSum 为其中收货单头 po_id 为 NULL
 * （迁移期未回指订单头）部分的到货量；crossArrivalSum 为挂接到本行但收货单
 * 头指向其他订单的到货量（当前审计口径实测为 0，保留用于回归哨兵）。
 */
public class PurchaseReconcileLine
{
    private Long poItemId;

    private Long poId;

    private Integer lineNo;

    private String materialCode;

    /** LEGACY（create_by='CNERP' 迁移行）/ APP（新系统写入行） */
    private String cohort;

    private BigDecimal receivedQty;

    private BigDecimal arrivalSum;

    private BigDecimal qualifiedSum;

    private BigDecimal orphanArrivalSum;

    private BigDecimal crossArrivalSum;

    /** arrivalSum - receivedQty（审计前提句口径） */
    private BigDecimal gapArrival;

    /** qualifiedSum - receivedQty（合格量口径残余差异） */
    private BigDecimal gapQualified;

    private long receiptItemCount;

    public Long getPoItemId()
    {
        return poItemId;
    }

    public void setPoItemId(Long poItemId)
    {
        this.poItemId = poItemId;
    }

    public Long getPoId()
    {
        return poId;
    }

    public void setPoId(Long poId)
    {
        this.poId = poId;
    }

    public Integer getLineNo()
    {
        return lineNo;
    }

    public void setLineNo(Integer lineNo)
    {
        this.lineNo = lineNo;
    }

    public String getMaterialCode()
    {
        return materialCode;
    }

    public void setMaterialCode(String materialCode)
    {
        this.materialCode = materialCode;
    }

    public String getCohort()
    {
        return cohort;
    }

    public void setCohort(String cohort)
    {
        this.cohort = cohort;
    }

    public BigDecimal getReceivedQty()
    {
        return receivedQty;
    }

    public void setReceivedQty(BigDecimal receivedQty)
    {
        this.receivedQty = receivedQty;
    }

    public BigDecimal getArrivalSum()
    {
        return arrivalSum;
    }

    public void setArrivalSum(BigDecimal arrivalSum)
    {
        this.arrivalSum = arrivalSum;
    }

    public BigDecimal getQualifiedSum()
    {
        return qualifiedSum;
    }

    public void setQualifiedSum(BigDecimal qualifiedSum)
    {
        this.qualifiedSum = qualifiedSum;
    }

    public BigDecimal getOrphanArrivalSum()
    {
        return orphanArrivalSum;
    }

    public void setOrphanArrivalSum(BigDecimal orphanArrivalSum)
    {
        this.orphanArrivalSum = orphanArrivalSum;
    }

    public BigDecimal getCrossArrivalSum()
    {
        return crossArrivalSum;
    }

    public void setCrossArrivalSum(BigDecimal crossArrivalSum)
    {
        this.crossArrivalSum = crossArrivalSum;
    }

    public BigDecimal getGapArrival()
    {
        return gapArrival;
    }

    public void setGapArrival(BigDecimal gapArrival)
    {
        this.gapArrival = gapArrival;
    }

    public BigDecimal getGapQualified()
    {
        return gapQualified;
    }

    public void setGapQualified(BigDecimal gapQualified)
    {
        this.gapQualified = gapQualified;
    }

    public long getReceiptItemCount()
    {
        return receiptItemCount;
    }

    public void setReceiptItemCount(long receiptItemCount)
    {
        this.receiptItemCount = receiptItemCount;
    }
}
