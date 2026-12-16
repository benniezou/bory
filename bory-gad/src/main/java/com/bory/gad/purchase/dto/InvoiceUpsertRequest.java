package com.bory.gad.purchase.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 发票登记入参（GAD-02.1.8 §7）。
 *
 * <p>去重键是 (supplierId, invoiceNo, invoiceDate)：同键重复提交服务端拒绝并回已有发票号，
 * 金额与关联执行单可后续更正，但更正必须留痕。
 */
public class InvoiceUpsertRequest {

    private Long companyId;

    /** 更正时必填，新增留空。 */
    private Long id;

    private Long supplierId;

    private String invoiceNo;

    private String invoiceCode;

    private LocalDate invoiceDate;

    /** VAT_SPECIAL / VAT_COMMON / OTHER。 */
    private String invoiceType;

    /** 价税合计：口径与执行单金额一致（02.1.8 裁决 2）。 */
    private BigDecimal amount;

    private BigDecimal taxAmount;

    private BigDecimal taxRate;

    private String currencyCode;

    /** 关联执行单（落 execution_refs JSON 数组）。 */
    private List<Long> executionIds;

    /** 关联请购单（落 request_refs JSON 数组）。 */
    private List<Long> requestIds;

    private List<String> attachmentRefs;

    private String remark;

    /** 乐观锁版本，更正必填。 */
    private Integer version;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
    public String getInvoiceNo() { return invoiceNo; }
    public void setInvoiceNo(String invoiceNo) { this.invoiceNo = invoiceNo; }
    public String getInvoiceCode() { return invoiceCode; }
    public void setInvoiceCode(String invoiceCode) { this.invoiceCode = invoiceCode; }
    public LocalDate getInvoiceDate() { return invoiceDate; }
    public void setInvoiceDate(LocalDate invoiceDate) { this.invoiceDate = invoiceDate; }
    public String getInvoiceType() { return invoiceType; }
    public void setInvoiceType(String invoiceType) { this.invoiceType = invoiceType; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public BigDecimal getTaxAmount() { return taxAmount; }
    public void setTaxAmount(BigDecimal taxAmount) { this.taxAmount = taxAmount; }
    public BigDecimal getTaxRate() { return taxRate; }
    public void setTaxRate(BigDecimal taxRate) { this.taxRate = taxRate; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public List<Long> getExecutionIds() { return executionIds; }
    public void setExecutionIds(List<Long> executionIds) { this.executionIds = executionIds; }
    public List<Long> getRequestIds() { return requestIds; }
    public void setRequestIds(List<Long> requestIds) { this.requestIds = requestIds; }
    public List<String> getAttachmentRefs() { return attachmentRefs; }
    public void setAttachmentRefs(List<String> attachmentRefs) { this.attachmentRefs = attachmentRefs; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
}
