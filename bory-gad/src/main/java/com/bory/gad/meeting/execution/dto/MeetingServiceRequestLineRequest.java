package com.bory.gad.meeting.execution.dto;

import java.math.BigDecimal;

/** 会议服务申请明细请求（gad_meeting_service_request_line）。 */
public class MeetingServiceRequestLineRequest {

    /** 行号（同一申请内唯一；为空时按列表顺序从 1 递增） */
    private Integer lineNo;

    /** RESOURCE/CONSUMABLE/FOOD/SERVICE/OTHER */
    private String itemType;

    /** GAD-03 办公资源档案 ID（可空；仅引用，不创建/修改资源档案） */
    private Long resourceId;

    private String itemName;

    private String specification;

    /** 数量（> 0；为空默认 1） */
    private BigDecimal quantity;

    private String unitCode;

    /** 预计单价（>= 0） */
    private BigDecimal estimatedUnitPrice;

    /** 实际金额（>= 0） */
    private BigDecimal actualAmount;

    private String remark;

    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }
    public String getItemType() { return itemType; }
    public void setItemType(String itemType) { this.itemType = itemType; }
    public Long getResourceId() { return resourceId; }
    public void setResourceId(Long resourceId) { this.resourceId = resourceId; }
    public String getItemName() { return itemName; }
    public void setItemName(String itemName) { this.itemName = itemName; }
    public String getSpecification() { return specification; }
    public void setSpecification(String specification) { this.specification = specification; }
    public BigDecimal getQuantity() { return quantity; }
    public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }
    public String getUnitCode() { return unitCode; }
    public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
    public BigDecimal getEstimatedUnitPrice() { return estimatedUnitPrice; }
    public void setEstimatedUnitPrice(BigDecimal estimatedUnitPrice) { this.estimatedUnitPrice = estimatedUnitPrice; }
    public BigDecimal getActualAmount() { return actualAmount; }
    public void setActualAmount(BigDecimal actualAmount) { this.actualAmount = actualAmount; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
