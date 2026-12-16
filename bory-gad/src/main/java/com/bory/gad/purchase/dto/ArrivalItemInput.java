package com.bory.gad.purchase.dto;

import java.math.BigDecimal;

/**
 * 到货明细录入（GAD-02.1.6 §5）。
 *
 * <p>到货只写实到量与凭证，不触碰库存；物品编码/名称/单位由服务端按物品档案回填快照，
 * 前端传值不作为落库依据。
 */
public class ArrivalItemInput {

    /** 采购执行明细ID（可空，无执行明细时按请购明细登记） */
    private Long executionItemId;

    /** 请购明细ID（必填，回写已验收/已入库数量链的锚点） */
    private Long requestLineId;

    private Long itemId;

    private String unitCode;

    /** 实际到货数量，&gt;0 */
    private BigDecimal arrivedQty;

    /** 批次号，无批次传空或不传（落库为空串） */
    private String lotNo;

    public Long getExecutionItemId() { return executionItemId; }
    public void setExecutionItemId(Long executionItemId) { this.executionItemId = executionItemId; }
    public Long getRequestLineId() { return requestLineId; }
    public void setRequestLineId(Long requestLineId) { this.requestLineId = requestLineId; }
    public Long getItemId() { return itemId; }
    public void setItemId(Long itemId) { this.itemId = itemId; }
    public String getUnitCode() { return unitCode; }
    public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
    public BigDecimal getArrivedQty() { return arrivedQty; }
    public void setArrivedQty(BigDecimal arrivedQty) { this.arrivedQty = arrivedQty; }
    public String getLotNo() { return lotNo; }
    public void setLotNo(String lotNo) { this.lotNo = lotNo; }
}
