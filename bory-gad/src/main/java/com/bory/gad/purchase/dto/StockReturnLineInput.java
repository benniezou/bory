package com.bory.gad.purchase.dto;

import java.math.BigDecimal;

/**
 * 退库明细录入。
 *
 * <p>创建/修改只填申请段（issueLineId + returnedQty + remark）；物品、单位、批次由服务端
 * 从原领用明细带出并只读（02.2.3 §6：批次不得擅自更换）。检查段（acceptedQty/rejectedQty/
 * qualityCondition）只在检查动作里写入。
 */
public class StockReturnLineInput {

    private Long id;

    private Long issueLineId;

    private BigDecimal returnedQty;

    private BigDecimal acceptedQty;

    private BigDecimal rejectedQty;

    /** GOOD/DAMAGED/OPENED/OTHER */
    private String qualityCondition;

    private String remark;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getIssueLineId() { return issueLineId; }
    public void setIssueLineId(Long issueLineId) { this.issueLineId = issueLineId; }
    public BigDecimal getReturnedQty() { return returnedQty; }
    public void setReturnedQty(BigDecimal returnedQty) { this.returnedQty = returnedQty; }
    public BigDecimal getAcceptedQty() { return acceptedQty; }
    public void setAcceptedQty(BigDecimal acceptedQty) { this.acceptedQty = acceptedQty; }
    public BigDecimal getRejectedQty() { return rejectedQty; }
    public void setRejectedQty(BigDecimal rejectedQty) { this.rejectedQty = rejectedQty; }
    public String getQualityCondition() { return qualityCondition; }
    public void setQualityCondition(String qualityCondition) { this.qualityCondition = qualityCondition; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
