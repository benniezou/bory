package com.bory.gad.affair.seal.vo;

/** SEAL-06 对方公司统计（按对方/币种分组，避免跨币种直接求和）。 */
public class SealCounterpartyReportVO {

    private String companyKey;
    private String companyName;
    private String counterpartyName;
    private String currencyCode;
    private Long contractCount;
    private String totalAmount;

    public SealCounterpartyReportVO() { }
    public SealCounterpartyReportVO(String companyKey, String companyName, String counterpartyName,
                                    String currencyCode, Long contractCount, String totalAmount) {
        this.companyKey = companyKey;
        this.companyName = companyName;
        this.counterpartyName = counterpartyName;
        this.currencyCode = currencyCode;
        this.contractCount = contractCount;
        this.totalAmount = totalAmount;
    }
    public String getCompanyKey() { return companyKey; }
    public void setCompanyKey(String companyKey) { this.companyKey = companyKey; }
    public String getCompanyName() { return companyName; }
    public void setCompanyName(String companyName) { this.companyName = companyName; }
    public String getCounterpartyName() { return counterpartyName; }
    public void setCounterpartyName(String counterpartyName) { this.counterpartyName = counterpartyName; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public Long getContractCount() { return contractCount; }
    public void setContractCount(Long contractCount) { this.contractCount = contractCount; }
    public String getTotalAmount() { return totalAmount; }
    public void setTotalAmount(String totalAmount) { this.totalAmount = totalAmount; }
}
