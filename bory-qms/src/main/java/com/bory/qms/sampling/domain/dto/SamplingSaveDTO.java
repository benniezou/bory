package com.bory.qms.sampling.domain.dto;

import java.util.List;

import com.bory.qms.sampling.domain.SamplingPlan;
import com.bory.qms.sampling.domain.SamplingRule;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.Valid;

/** 抽样方案保存（主表 + 规则集） */
public class SamplingSaveDTO
{
    @NotNull(message = "抽样方案编码与名称必填")
    private SamplingPlan plan;

    @NotEmpty(message = "抽样方案未配置任何抽样规则")
    private List<@Valid SamplingRule> rules;

    public SamplingPlan getPlan() { return plan; }
    public void setPlan(SamplingPlan v) { this.plan = v; }
    public List<SamplingRule> getRules() { return rules; }
    public void setRules(List<SamplingRule> v) { this.rules = v; }
}
