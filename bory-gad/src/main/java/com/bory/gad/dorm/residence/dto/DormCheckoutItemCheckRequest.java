package com.bory.gad.dorm.residence.dto;

import java.math.BigDecimal;

public class DormCheckoutItemCheckRequest {
    private Long companyId;
    private String inspectionNote;
    private String itemCondition;
    private BigDecimal actualQuantity;
    private BigDecimal deductionAmount;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getInspectionNote() { return inspectionNote; }
    public void setInspectionNote(String inspectionNote) { this.inspectionNote = inspectionNote; }
    public String getItemCondition() { return itemCondition; }
    public void setItemCondition(String itemCondition) { this.itemCondition = itemCondition; }
    public BigDecimal getActualQuantity() { return actualQuantity; }
    public void setActualQuantity(BigDecimal actualQuantity) { this.actualQuantity = actualQuantity; }
    public BigDecimal getDeductionAmount() { return deductionAmount; }
    public void setDeductionAmount(BigDecimal deductionAmount) { this.deductionAmount = deductionAmount; }
}
