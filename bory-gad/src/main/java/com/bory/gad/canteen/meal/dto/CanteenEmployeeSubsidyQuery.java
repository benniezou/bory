package com.bory.gad.canteen.meal.dto;

/** 员工餐饮补贴资格分页查询条件。 */
public class CanteenEmployeeSubsidyQuery {

    private Long companyId;

    private Long employeeId;

    private Long subsidyRuleId;

    private String subsidyStatus;

    private String sourceType;

    private String keyword;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getEmployeeId() { return employeeId; }
    public void setEmployeeId(Long employeeId) { this.employeeId = employeeId; }
    public Long getSubsidyRuleId() { return subsidyRuleId; }
    public void setSubsidyRuleId(Long subsidyRuleId) { this.subsidyRuleId = subsidyRuleId; }
    public String getSubsidyStatus() { return subsidyStatus; }
    public void setSubsidyStatus(String subsidyStatus) { this.subsidyStatus = subsidyStatus; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
