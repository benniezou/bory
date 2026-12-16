package com.bory.qms.inspection.domain.dto;

import java.util.List;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.Valid;

/** 实测结果录入（整单覆盖式保存当前样本） */
public class ResultSaveDTO
{
    @NotNull(message = "执行单ID必填")
    private Long orderId;

    private List<@Valid ResultEntry> results;

    public Long getOrderId() { return orderId; }
    public void setOrderId(Long v) { this.orderId = v; }
    public List<ResultEntry> getResults() { return results; }
    public void setResults(List<ResultEntry> v) { this.results = v; }
}
