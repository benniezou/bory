package com.bory.qms.inspection.domain.dto;

import java.util.List;

import com.bory.qms.inspection.domain.InspectionPlan;
import com.bory.qms.inspection.domain.InspectionPlanItem;
import com.bory.qms.inspection.domain.InspectionPlanScope;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.Valid;

/** 检验方案保存（主表 + 适用范围 + 项目） */
public class PlanSaveDTO
{
    @NotNull(message = "检验方案编码与名称必填")
    private InspectionPlan plan;

    private List<@Valid InspectionPlanScope> scopes;

    @NotEmpty(message = "检验方案至少配置一个检验项目")
    private List<@Valid InspectionPlanItem> items;

    public InspectionPlan getPlan() { return plan; }
    public void setPlan(InspectionPlan v) { this.plan = v; }
    public List<InspectionPlanScope> getScopes() { return scopes; }
    public void setScopes(List<InspectionPlanScope> v) { this.scopes = v; }
    public List<InspectionPlanItem> getItems() { return items; }
    public void setItems(List<InspectionPlanItem> v) { this.items = v; }
}
