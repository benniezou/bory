package com.bory.gad.purchase.dto;

import java.math.BigDecimal;

/**
 * 验收明细录入（GAD-02.1.6 §6）。
 *
 * <p>三个数量由前端并列提交，服务端强校验 {@code receivedQty = qualifiedQty + unqualifiedQty}，
 * 不等直接拒绝（02.5.3.2.4 D06 / ACC-E03）；实收量还不得超过到货明细的未验量（ACC-X04）。
 */
public class AcceptanceLineInput {

    /** 到货登记明细ID（必填，验收以到货事实为来源） */
    private Long arrivalItemId;

    /** 实收数量 */
    private BigDecimal receivedQty;

    /** 合格数量 */
    private BigDecimal qualifiedQty;

    /** 不合格数量（走 ACCEPTANCE_RETURN，与领用退库 STOCK_RETURN 严格区分） */
    private BigDecimal unqualifiedQty;

    /** 批次号，无批次传空 */
    private String lotNo;

    /** QUALIFIED/UNQUALIFIED/WAIVED，可空由服务端按数量推导 */
    private String qualityResult;

    /** WAREHOUSE/DIRECT_DELIVERY/REJECTED，缺省 WAREHOUSE；DIRECT_DELIVERY 归直交切片口径 */
    private String disposition;

    /** 验收单价（可空；无单价不记金额，入库成本按库存口径留空） */
    private BigDecimal unitPrice;

    private String remark;

    public Long getArrivalItemId() { return arrivalItemId; }
    public void setArrivalItemId(Long arrivalItemId) { this.arrivalItemId = arrivalItemId; }
    public BigDecimal getReceivedQty() { return receivedQty; }
    public void setReceivedQty(BigDecimal receivedQty) { this.receivedQty = receivedQty; }
    public BigDecimal getQualifiedQty() { return qualifiedQty; }
    public void setQualifiedQty(BigDecimal qualifiedQty) { this.qualifiedQty = qualifiedQty; }
    public BigDecimal getUnqualifiedQty() { return unqualifiedQty; }
    public void setUnqualifiedQty(BigDecimal unqualifiedQty) { this.unqualifiedQty = unqualifiedQty; }
    public String getLotNo() { return lotNo; }
    public void setLotNo(String lotNo) { this.lotNo = lotNo; }
    public String getQualityResult() { return qualityResult; }
    public void setQualityResult(String qualityResult) { this.qualityResult = qualityResult; }
    public String getDisposition() { return disposition; }
    public void setDisposition(String disposition) { this.disposition = disposition; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
