package com.bory.gad.affair.seal.vo;

/** SEAL-03 用印申请统计（按申请状态）。 */
public class SealApplicationReportVO {

    private String companyKey;
    private String companyName;
    private String applicationStatus;
    private Long count;

    public SealApplicationReportVO() { }
    public SealApplicationReportVO(String companyKey, String companyName, String applicationStatus, Long count) {
        this.companyKey = companyKey;
        this.companyName = companyName;
        this.applicationStatus = applicationStatus;
        this.count = count;
    }
    public String getCompanyKey() { return companyKey; }
    public void setCompanyKey(String companyKey) { this.companyKey = companyKey; }
    public String getCompanyName() { return companyName; }
    public void setCompanyName(String companyName) { this.companyName = companyName; }
    public String getApplicationStatus() { return applicationStatus; }
    public void setApplicationStatus(String applicationStatus) { this.applicationStatus = applicationStatus; }
    public Long getCount() { return count; }
    public void setCount(Long count) { this.count = count; }
}
