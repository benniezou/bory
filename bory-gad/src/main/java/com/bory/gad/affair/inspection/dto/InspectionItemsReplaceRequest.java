package com.bory.gad.affair.inspection.dto;

import java.util.List;

/** 行政巡检项目整单替换请求（全量覆盖计划下项目）。 */
public class InspectionItemsReplaceRequest {

    private Long companyId;

    private List<InspectionItemInput> items;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public List<InspectionItemInput> getItems() { return items; }
    public void setItems(List<InspectionItemInput> items) { this.items = items; }
}
