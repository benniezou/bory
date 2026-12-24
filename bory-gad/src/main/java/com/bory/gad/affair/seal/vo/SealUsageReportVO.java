package com.bory.gad.affair.seal.vo;

/** SEAL-02 印章使用统计（按印章/月份/部门）。 */
public class SealUsageReportVO {

    private String companyKey;
    private String companyName;
    private String sealId;
    private String sealCode;
    private String sealName;
    private String month;
    private String departmentId;
    private Long usageCount;
    private Long totalDocumentCount;

    public SealUsageReportVO() { }
    public SealUsageReportVO(String companyKey, String companyName, String sealId, String sealCode, String sealName,
                             String month, String departmentId, Long usageCount, Long totalDocumentCount) {
        this.companyKey = companyKey;
        this.companyName = companyName;
        this.sealId = sealId;
        this.sealCode = sealCode;
        this.sealName = sealName;
        this.month = month;
        this.departmentId = departmentId;
        this.usageCount = usageCount;
        this.totalDocumentCount = totalDocumentCount;
    }
    public String getCompanyKey() { return companyKey; }
    public void setCompanyKey(String companyKey) { this.companyKey = companyKey; }
    public String getCompanyName() { return companyName; }
    public void setCompanyName(String companyName) { this.companyName = companyName; }
    public String getSealId() { return sealId; }
    public void setSealId(String sealId) { this.sealId = sealId; }
    public String getSealCode() { return sealCode; }
    public void setSealCode(String sealCode) { this.sealCode = sealCode; }
    public String getSealName() { return sealName; }
    public void setSealName(String sealName) { this.sealName = sealName; }
    public String getMonth() { return month; }
    public void setMonth(String month) { this.month = month; }
    public String getDepartmentId() { return departmentId; }
    public void setDepartmentId(String departmentId) { this.departmentId = departmentId; }
    public Long getUsageCount() { return usageCount; }
    public void setUsageCount(Long usageCount) { this.usageCount = usageCount; }
    public Long getTotalDocumentCount() { return totalDocumentCount; }
    public void setTotalDocumentCount(Long totalDocumentCount) { this.totalDocumentCount = totalDocumentCount; }
}
