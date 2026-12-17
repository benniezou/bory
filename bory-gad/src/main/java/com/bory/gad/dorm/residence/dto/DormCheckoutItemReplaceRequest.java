package com.bory.gad.dorm.residence.dto;

import java.util.List;

public class DormCheckoutItemReplaceRequest {
    private Long companyId;
    private Long checkoutApplicationId;
    private List<DormCheckoutItemRequest> items;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getCheckoutApplicationId() { return checkoutApplicationId; }
    public void setCheckoutApplicationId(Long checkoutApplicationId) { this.checkoutApplicationId = checkoutApplicationId; }
    public List<DormCheckoutItemRequest> getItems() { return items; }
    public void setItems(List<DormCheckoutItemRequest> items) { this.items = items; }
}
