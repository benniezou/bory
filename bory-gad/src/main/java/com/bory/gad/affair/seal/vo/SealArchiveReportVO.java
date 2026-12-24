package com.bory.gad.affair.seal.vo;

/** SEAL-01 印章档案统计（按公司/类型/状态；GAD 单公司统一口径）。 */
public class SealArchiveReportVO {

    private String companyKey;
    private String companyName;
    private String sealType;
    private String sealStatus;
    private Long count;

    public SealArchiveReportVO() { }
    public SealArchiveReportVO(String companyKey, String companyName, String sealType, String sealStatus, Long count) {
        this.companyKey = companyKey;
        this.companyName = companyName;
        this.sealType = sealType;
        this.sealStatus = sealStatus;
        this.count = count;
    }
    public String getCompanyKey() { return companyKey; }
    public void setCompanyKey(String companyKey) { this.companyKey = companyKey; }
    public String getCompanyName() { return companyName; }
    public void setCompanyName(String companyName) { this.companyName = companyName; }
    public String getSealType() { return sealType; }
    public void setSealType(String sealType) { this.sealType = sealType; }
    public String getSealStatus() { return sealStatus; }
    public void setSealStatus(String sealStatus) { this.sealStatus = sealStatus; }
    public Long getCount() { return count; }
    public void setCount(Long count) { this.count = count; }
}
