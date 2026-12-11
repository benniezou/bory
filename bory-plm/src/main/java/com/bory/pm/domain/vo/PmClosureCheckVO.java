package com.bory.pm.domain.vo;

import java.util.List;

/**
 * 结项检查结果（实时计算，不落库）
 *
 * @author bory
 * @date 2026-12-08
 */
public class PmClosureCheckVO
{
    private Long projectId;
    private Boolean passed;
    private List<Item> items;
    private Integer unresolvedIssueCount;
    private Integer unconfirmedCostCount;

    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }
    public Boolean getPassed() { return passed; }
    public void setPassed(Boolean passed) { this.passed = passed; }
    public List<Item> getItems() { return items; }
    public void setItems(List<Item> items) { this.items = items; }
    public Integer getUnresolvedIssueCount() { return unresolvedIssueCount; }
    public void setUnresolvedIssueCount(Integer unresolvedIssueCount) { this.unresolvedIssueCount = unresolvedIssueCount; }
    public Integer getUnconfirmedCostCount() { return unconfirmedCostCount; }
    public void setUnconfirmedCostCount(Integer unconfirmedCostCount) { this.unconfirmedCostCount = unconfirmedCostCount; }

    /** 单项检查结果 */
    public static class Item
    {
        private String code;
        private String label;
        /** PASS/FAIL */
        private String result;
        private String detail;

        public Item()
        {
        }

        public Item(String code, String label, String result, String detail)
        {
            this.code = code;
            this.label = label;
            this.result = result;
            this.detail = detail;
        }

        public String getCode() { return code; }
        public void setCode(String code) { this.code = code; }
        public String getLabel() { return label; }
        public void setLabel(String label) { this.label = label; }
        public String getResult() { return result; }
        public void setResult(String result) { this.result = result; }
        public String getDetail() { return detail; }
        public void setDetail(String detail) { this.detail = detail; }
    }
}
