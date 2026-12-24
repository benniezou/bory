package com.bory.gad.expense.allocation.vo;

/** 按规则试算分摊结果出参。 */
public class ExpenseAllocationRulePreviewVO {

    private String ruleId;
    private String ruleCode;
    private Integer ruleVersion;
    private String ruleType;
    private String totalAmount;
    private int itemCount;
    private String ratioTotal;
    private String amountTotal;
    private java.util.List<ExpenseAllocationPreviewLineVO> lines;

    public String getRuleId() { return ruleId; }
    public void setRuleId(String ruleId) { this.ruleId = ruleId; }
    public String getRuleCode() { return ruleCode; }
    public void setRuleCode(String ruleCode) { this.ruleCode = ruleCode; }
    public Integer getRuleVersion() { return ruleVersion; }
    public void setRuleVersion(Integer ruleVersion) { this.ruleVersion = ruleVersion; }
    public String getRuleType() { return ruleType; }
    public void setRuleType(String ruleType) { this.ruleType = ruleType; }
    public String getTotalAmount() { return totalAmount; }
    public void setTotalAmount(String totalAmount) { this.totalAmount = totalAmount; }
    public int getItemCount() { return itemCount; }
    public void setItemCount(int itemCount) { this.itemCount = itemCount; }
    public String getRatioTotal() { return ratioTotal; }
    public void setRatioTotal(String ratioTotal) { this.ratioTotal = ratioTotal; }
    public String getAmountTotal() { return amountTotal; }
    public void setAmountTotal(String amountTotal) { this.amountTotal = amountTotal; }
    public java.util.List<ExpenseAllocationPreviewLineVO> getLines() { return lines; }
    public void setLines(java.util.List<ExpenseAllocationPreviewLineVO> lines) { this.lines = lines; }
}
