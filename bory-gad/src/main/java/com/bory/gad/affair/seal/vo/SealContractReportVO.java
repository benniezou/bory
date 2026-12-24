package com.bory.gad.affair.seal.vo;

/** SEAL-04 合同金额统计（按币种/文件类型分组，不同币种不得直接求和）。 */
public class SealContractReportVO {

    private String companyKey;
    private String companyName;
    private String currencyCode;
    private String documentType;
    private Long contractCount;
    private String totalAmount;

    public SealContractReportVO() { }
    public SealContractReportVO(String companyKey, String companyName, String currencyCode, String documentType,
                                Long contractCount, String totalAmount) {
        this.companyKey = companyKey;
        this.companyName = companyName;
        this.currencyCode = currencyCode;
        this.documentType = documentType;
        this.contractCount = contractCount;
        this.totalAmount = totalAmount;
    }
    public String getCompanyKey() { return companyKey; }
    public void setCompanyKey(String companyKey) { this.companyKey = companyKey; }
    public String getCompanyName() { return companyName; }
    public void setCompanyName(String companyName) { this.companyName = companyName; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getDocumentType() { return documentType; }
    public void setDocumentType(String documentType) { this.documentType = documentType; }
    public Long getContractCount() { return contractCount; }
    public void setContractCount(Long contractCount) { this.contractCount = contractCount; }
    public String getTotalAmount() { return totalAmount; }
    public void setTotalAmount(String totalAmount) { this.totalAmount = totalAmount; }
}
