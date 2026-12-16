package com.bory.gad.purchase.dto;

import java.math.BigDecimal;

/** 库存冲销申请请求：针对一条已过账库存流水。 */
public class StockReversalUpsertRequest {

    private Long companyId;

    private Long originalTransactionId;

    /** 为空时默认整笔冲销（= 原流水数量） */
    private BigDecimal reversalQty;

    private String reversalReason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getOriginalTransactionId() { return originalTransactionId; }
    public void setOriginalTransactionId(Long originalTransactionId) { this.originalTransactionId = originalTransactionId; }
    public BigDecimal getReversalQty() { return reversalQty; }
    public void setReversalQty(BigDecimal reversalQty) { this.reversalQty = reversalQty; }
    public String getReversalReason() { return reversalReason; }
    public void setReversalReason(String reversalReason) { this.reversalReason = reversalReason; }
}
