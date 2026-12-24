package com.bory.crm.contract.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * CRM-04 销售合同请求与查询对象。
 */
public final class CrmContractDtos
{
    private CrmContractDtos()
    {
    }

    public static class Query extends BaseEntity
    {
        private static final long serialVersionUID = 1L;

        private String keyword;
        private String contractNo;
        private String contractName;
        private String contractType;
        private String contractStatus;
        private Long customerId;
        private Long contactId;
        private Long ownerEmployeeId;
        private Long deptId;
        private Long sourceQuoteId;
        private Long sourceQuoteVersionId;
        private String currencyCode;

        public String getKeyword() { return keyword; }
        public void setKeyword(String keyword) { this.keyword = keyword; }
        public String getContractNo() { return contractNo; }
        public void setContractNo(String contractNo) { this.contractNo = contractNo; }
        public String getContractName() { return contractName; }
        public void setContractName(String contractName) { this.contractName = contractName; }
        public String getContractType() { return contractType; }
        public void setContractType(String contractType) { this.contractType = contractType; }
        public String getContractStatus() { return contractStatus; }
        public void setContractStatus(String contractStatus) { this.contractStatus = contractStatus; }
        public Long getCustomerId() { return customerId; }
        public void setCustomerId(Long customerId) { this.customerId = customerId; }
        public Long getContactId() { return contactId; }
        public void setContactId(Long contactId) { this.contactId = contactId; }
        public Long getOwnerEmployeeId() { return ownerEmployeeId; }
        public void setOwnerEmployeeId(Long ownerEmployeeId) { this.ownerEmployeeId = ownerEmployeeId; }
        public Long getDeptId() { return deptId; }
        public void setDeptId(Long deptId) { this.deptId = deptId; }
        public Long getSourceQuoteId() { return sourceQuoteId; }
        public void setSourceQuoteId(Long sourceQuoteId) { this.sourceQuoteId = sourceQuoteId; }
        public Long getSourceQuoteVersionId() { return sourceQuoteVersionId; }
        public void setSourceQuoteVersionId(Long sourceQuoteVersionId) { this.sourceQuoteVersionId = sourceQuoteVersionId; }
        public String getCurrencyCode() { return currencyCode; }
        public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    }

    /**
     * 合同明细行请求（直接创建/修改草稿）。金额由服务端按数量、单价、折扣、税率重算。
     */
    public static class ContractItemRequest
    {
        @NotNull(message = "明细行号不能为空")
        @Min(value = 1, message = "明细行号必须大于0")
        private Integer lineNo;

        private Long productId;

        @NotBlank(message = "产品编码不能为空")
        @Size(max = 64, message = "产品编码不能超过64个字符")
        private String productCode;

        @NotBlank(message = "产品名称不能为空")
        @Size(max = 200, message = "产品名称不能超过200个字符")
        private String productName;

        @Size(max = 500, message = "产品规格不能超过500个字符")
        private String specification;

        @NotBlank(message = "计量单位不能为空")
        @Size(max = 32, message = "计量单位不能超过32个字符")
        private String unitCode;

        @NotNull(message = "合同数量不能为空")
        @DecimalMin(value = "0", inclusive = false, message = "合同数量必须大于0")
        private BigDecimal quantity;

        @NotNull(message = "合同单价不能为空")
        @DecimalMin(value = "0", message = "合同单价不能为负数")
        private BigDecimal unitPrice;

        @DecimalMin(value = "0", message = "折扣系数不能小于0")
        @DecimalMax(value = "1", message = "折扣系数不能大于1")
        private BigDecimal discountRate;

        @DecimalMin(value = "0", message = "税率不能小于0")
        @DecimalMax(value = "1", message = "税率不能大于1")
        private BigDecimal taxRate;

        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate deliveryDate;

        @Size(max = 500, message = "明细备注不能超过500个字符")
        private String remarks;

        public Integer getLineNo() { return lineNo; }
        public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }
        public Long getProductId() { return productId; }
        public void setProductId(Long productId) { this.productId = productId; }
        public String getProductCode() { return productCode; }
        public void setProductCode(String productCode) { this.productCode = productCode; }
        public String getProductName() { return productName; }
        public void setProductName(String productName) { this.productName = productName; }
        public String getSpecification() { return specification; }
        public void setSpecification(String specification) { this.specification = specification; }
        public String getUnitCode() { return unitCode; }
        public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
        public BigDecimal getQuantity() { return quantity; }
        public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }
        public BigDecimal getUnitPrice() { return unitPrice; }
        public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }
        public BigDecimal getDiscountRate() { return discountRate; }
        public void setDiscountRate(BigDecimal discountRate) { this.discountRate = discountRate; }
        public BigDecimal getTaxRate() { return taxRate; }
        public void setTaxRate(BigDecimal taxRate) { this.taxRate = taxRate; }
        public LocalDate getDeliveryDate() { return deliveryDate; }
        public void setDeliveryDate(LocalDate deliveryDate) { this.deliveryDate = deliveryDate; }
        public String getRemarks() { return remarks; }
        public void setRemarks(String remarks) { this.remarks = remarks; }
    }

    /**
     * 报价转合同时选择的报价明细（可选）。不传 items 时默认整版复制报价明细。
     */
    public static class QuoteItemRequest
    {
        @NotNull(message = "来源报价明细不能为空")
        private Long sourceQuoteItemId;

        @DecimalMin(value = "0", inclusive = false, message = "合同数量必须大于0")
        private BigDecimal quantity;

        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate deliveryDate;

        @Size(max = 500, message = "明细备注不能超过500个字符")
        private String remarks;

        public Long getSourceQuoteItemId() { return sourceQuoteItemId; }
        public void setSourceQuoteItemId(Long sourceQuoteItemId) { this.sourceQuoteItemId = sourceQuoteItemId; }
        public BigDecimal getQuantity() { return quantity; }
        public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }
        public LocalDate getDeliveryDate() { return deliveryDate; }
        public void setDeliveryDate(LocalDate deliveryDate) { this.deliveryDate = deliveryDate; }
        public String getRemarks() { return remarks; }
        public void setRemarks(String remarks) { this.remarks = remarks; }
    }

    public static class CreateRequest
    {
        @NotNull(message = "客户不能为空")
        private Long customerId;

        private Long contactId;

        @NotBlank(message = "合同名称不能为空")
        @Size(max = 200, message = "合同名称不能超过200个字符")
        private String contractName;

        @Size(max = 32, message = "合同类型不能超过32个字符")
        private String contractType;

        private Long deptId;

        @NotNull(message = "合同负责人不能为空")
        private Long ownerEmployeeId;

        @Size(max = 200, message = "签约主体名称不能超过200个字符")
        private String sellerNameSnapshot;

        @NotBlank(message = "合同币种不能为空")
        @Size(max = 12, message = "合同币种不能超过12个字符")
        private String currencyCode;

        @DecimalMin(value = "0", inclusive = false, message = "参考汇率必须大于0")
        private BigDecimal exchangeRate;

        private Integer taxIncluded;

        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate signedDate;

        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate effectiveDate;

        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate expiryDate;

        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate deliveryDate;

        @Size(max = 2000, message = "付款条款不能超过2000个字符")
        private String paymentTerms;

        @Size(max = 2000, message = "交付条款不能超过2000个字符")
        private String deliveryTerms;

        @Size(max = 2000, message = "保固条款不能超过2000个字符")
        private String warrantyTerms;

        private String otherTerms;

        @Size(max = 1000, message = "合同备注不能超过1000个字符")
        private String remarks;

        @NotEmpty(message = "合同明细不能为空")
        @Valid
        private List<ContractItemRequest> items;

        public Long getCustomerId() { return customerId; }
        public void setCustomerId(Long customerId) { this.customerId = customerId; }
        public Long getContactId() { return contactId; }
        public void setContactId(Long contactId) { this.contactId = contactId; }
        public String getContractName() { return contractName; }
        public void setContractName(String contractName) { this.contractName = contractName; }
        public String getContractType() { return contractType; }
        public void setContractType(String contractType) { this.contractType = contractType; }
        public Long getDeptId() { return deptId; }
        public void setDeptId(Long deptId) { this.deptId = deptId; }
        public Long getOwnerEmployeeId() { return ownerEmployeeId; }
        public void setOwnerEmployeeId(Long ownerEmployeeId) { this.ownerEmployeeId = ownerEmployeeId; }
        public String getSellerNameSnapshot() { return sellerNameSnapshot; }
        public void setSellerNameSnapshot(String sellerNameSnapshot) { this.sellerNameSnapshot = sellerNameSnapshot; }
        public String getCurrencyCode() { return currencyCode; }
        public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
        public BigDecimal getExchangeRate() { return exchangeRate; }
        public void setExchangeRate(BigDecimal exchangeRate) { this.exchangeRate = exchangeRate; }
        public Integer getTaxIncluded() { return taxIncluded; }
        public void setTaxIncluded(Integer taxIncluded) { this.taxIncluded = taxIncluded; }
        public LocalDate getSignedDate() { return signedDate; }
        public void setSignedDate(LocalDate signedDate) { this.signedDate = signedDate; }
        public LocalDate getEffectiveDate() { return effectiveDate; }
        public void setEffectiveDate(LocalDate effectiveDate) { this.effectiveDate = effectiveDate; }
        public LocalDate getExpiryDate() { return expiryDate; }
        public void setExpiryDate(LocalDate expiryDate) { this.expiryDate = expiryDate; }
        public LocalDate getDeliveryDate() { return deliveryDate; }
        public void setDeliveryDate(LocalDate deliveryDate) { this.deliveryDate = deliveryDate; }
        public String getPaymentTerms() { return paymentTerms; }
        public void setPaymentTerms(String paymentTerms) { this.paymentTerms = paymentTerms; }
        public String getDeliveryTerms() { return deliveryTerms; }
        public void setDeliveryTerms(String deliveryTerms) { this.deliveryTerms = deliveryTerms; }
        public String getWarrantyTerms() { return warrantyTerms; }
        public void setWarrantyTerms(String warrantyTerms) { this.warrantyTerms = warrantyTerms; }
        public String getOtherTerms() { return otherTerms; }
        public void setOtherTerms(String otherTerms) { this.otherTerms = otherTerms; }
        public String getRemarks() { return remarks; }
        public void setRemarks(String remarks) { this.remarks = remarks; }
        public List<ContractItemRequest> getItems() { return items; }
        public void setItems(List<ContractItemRequest> items) { this.items = items; }
    }

    public static class UpdateRequest
    {
        private Integer version;
        private Long customerId;
        private Long sourceQuoteId;
        private Long sourceQuoteVersionId;
        private Long contactId;

        @NotBlank(message = "合同名称不能为空")
        @Size(max = 200, message = "合同名称不能超过200个字符")
        private String contractName;

        @Size(max = 32, message = "合同类型不能超过32个字符")
        private String contractType;

        private Long deptId;

        @NotNull(message = "合同负责人不能为空")
        private Long ownerEmployeeId;

        @Size(max = 200, message = "签约主体名称不能超过200个字符")
        private String sellerNameSnapshot;

        @NotBlank(message = "合同币种不能为空")
        @Size(max = 12, message = "合同币种不能超过12个字符")
        private String currencyCode;

        @DecimalMin(value = "0", inclusive = false, message = "参考汇率必须大于0")
        private BigDecimal exchangeRate;

        private Integer taxIncluded;

        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate signedDate;

        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate effectiveDate;

        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate expiryDate;

        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate deliveryDate;

        @Size(max = 2000, message = "付款条款不能超过2000个字符")
        private String paymentTerms;

        @Size(max = 2000, message = "交付条款不能超过2000个字符")
        private String deliveryTerms;

        @Size(max = 2000, message = "保固条款不能超过2000个字符")
        private String warrantyTerms;

        private String otherTerms;

        @Size(max = 1000, message = "合同备注不能超过1000个字符")
        private String remarks;

        @NotEmpty(message = "合同明细不能为空")
        @Valid
        private List<ContractItemRequest> items;

        public Integer getVersion() { return version; }
        public void setVersion(Integer version) { this.version = version; }
        public Long getCustomerId() { return customerId; }
        public void setCustomerId(Long customerId) { this.customerId = customerId; }
        public Long getSourceQuoteId() { return sourceQuoteId; }
        public void setSourceQuoteId(Long sourceQuoteId) { this.sourceQuoteId = sourceQuoteId; }
        public Long getSourceQuoteVersionId() { return sourceQuoteVersionId; }
        public void setSourceQuoteVersionId(Long sourceQuoteVersionId) { this.sourceQuoteVersionId = sourceQuoteVersionId; }
        public Long getContactId() { return contactId; }
        public void setContactId(Long contactId) { this.contactId = contactId; }
        public String getContractName() { return contractName; }
        public void setContractName(String contractName) { this.contractName = contractName; }
        public String getContractType() { return contractType; }
        public void setContractType(String contractType) { this.contractType = contractType; }
        public Long getDeptId() { return deptId; }
        public void setDeptId(Long deptId) { this.deptId = deptId; }
        public Long getOwnerEmployeeId() { return ownerEmployeeId; }
        public void setOwnerEmployeeId(Long ownerEmployeeId) { this.ownerEmployeeId = ownerEmployeeId; }
        public String getSellerNameSnapshot() { return sellerNameSnapshot; }
        public void setSellerNameSnapshot(String sellerNameSnapshot) { this.sellerNameSnapshot = sellerNameSnapshot; }
        public String getCurrencyCode() { return currencyCode; }
        public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
        public BigDecimal getExchangeRate() { return exchangeRate; }
        public void setExchangeRate(BigDecimal exchangeRate) { this.exchangeRate = exchangeRate; }
        public Integer getTaxIncluded() { return taxIncluded; }
        public void setTaxIncluded(Integer taxIncluded) { this.taxIncluded = taxIncluded; }
        public LocalDate getSignedDate() { return signedDate; }
        public void setSignedDate(LocalDate signedDate) { this.signedDate = signedDate; }
        public LocalDate getEffectiveDate() { return effectiveDate; }
        public void setEffectiveDate(LocalDate effectiveDate) { this.effectiveDate = effectiveDate; }
        public LocalDate getExpiryDate() { return expiryDate; }
        public void setExpiryDate(LocalDate expiryDate) { this.expiryDate = expiryDate; }
        public LocalDate getDeliveryDate() { return deliveryDate; }
        public void setDeliveryDate(LocalDate deliveryDate) { this.deliveryDate = deliveryDate; }
        public String getPaymentTerms() { return paymentTerms; }
        public void setPaymentTerms(String paymentTerms) { this.paymentTerms = paymentTerms; }
        public String getDeliveryTerms() { return deliveryTerms; }
        public void setDeliveryTerms(String deliveryTerms) { this.deliveryTerms = deliveryTerms; }
        public String getWarrantyTerms() { return warrantyTerms; }
        public void setWarrantyTerms(String warrantyTerms) { this.warrantyTerms = warrantyTerms; }
        public String getOtherTerms() { return otherTerms; }
        public void setOtherTerms(String otherTerms) { this.otherTerms = otherTerms; }
        public String getRemarks() { return remarks; }
        public void setRemarks(String remarks) { this.remarks = remarks; }
        public List<ContractItemRequest> getItems() { return items; }
        public void setItems(List<ContractItemRequest> items) { this.items = items; }
    }

    public static class FromQuoteVersionRequest
    {
        @NotNull(message = "报价版本不能为空")
        private Long sourceQuoteVersionId;

        private Long customerId;
        private Long contactId;

        @NotBlank(message = "合同名称不能为空")
        @Size(max = 200, message = "合同名称不能超过200个字符")
        private String contractName;

        @Size(max = 32, message = "合同类型不能超过32个字符")
        private String contractType;

        private Long deptId;

        @NotNull(message = "合同负责人不能为空")
        private Long ownerEmployeeId;

        @Size(max = 200, message = "签约主体名称不能超过200个字符")
        private String sellerNameSnapshot;

        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate signedDate;

        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate effectiveDate;

        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate expiryDate;

        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate deliveryDate;

        @Size(max = 2000, message = "付款条款不能超过2000个字符")
        private String paymentTerms;

        @Size(max = 2000, message = "交付条款不能超过2000个字符")
        private String deliveryTerms;

        @Size(max = 2000, message = "保固条款不能超过2000个字符")
        private String warrantyTerms;

        private String otherTerms;

        @Size(max = 1000, message = "合同备注不能超过1000个字符")
        private String remarks;

        @Valid
        private List<QuoteItemRequest> items;

        public Long getSourceQuoteVersionId() { return sourceQuoteVersionId; }
        public void setSourceQuoteVersionId(Long sourceQuoteVersionId) { this.sourceQuoteVersionId = sourceQuoteVersionId; }
        public Long getCustomerId() { return customerId; }
        public void setCustomerId(Long customerId) { this.customerId = customerId; }
        public Long getContactId() { return contactId; }
        public void setContactId(Long contactId) { this.contactId = contactId; }
        public String getContractName() { return contractName; }
        public void setContractName(String contractName) { this.contractName = contractName; }
        public String getContractType() { return contractType; }
        public void setContractType(String contractType) { this.contractType = contractType; }
        public Long getDeptId() { return deptId; }
        public void setDeptId(Long deptId) { this.deptId = deptId; }
        public Long getOwnerEmployeeId() { return ownerEmployeeId; }
        public void setOwnerEmployeeId(Long ownerEmployeeId) { this.ownerEmployeeId = ownerEmployeeId; }
        public String getSellerNameSnapshot() { return sellerNameSnapshot; }
        public void setSellerNameSnapshot(String sellerNameSnapshot) { this.sellerNameSnapshot = sellerNameSnapshot; }
        public LocalDate getSignedDate() { return signedDate; }
        public void setSignedDate(LocalDate signedDate) { this.signedDate = signedDate; }
        public LocalDate getEffectiveDate() { return effectiveDate; }
        public void setEffectiveDate(LocalDate effectiveDate) { this.effectiveDate = effectiveDate; }
        public LocalDate getExpiryDate() { return expiryDate; }
        public void setExpiryDate(LocalDate expiryDate) { this.expiryDate = expiryDate; }
        public LocalDate getDeliveryDate() { return deliveryDate; }
        public void setDeliveryDate(LocalDate deliveryDate) { this.deliveryDate = deliveryDate; }
        public String getPaymentTerms() { return paymentTerms; }
        public void setPaymentTerms(String paymentTerms) { this.paymentTerms = paymentTerms; }
        public String getDeliveryTerms() { return deliveryTerms; }
        public void setDeliveryTerms(String deliveryTerms) { this.deliveryTerms = deliveryTerms; }
        public String getWarrantyTerms() { return warrantyTerms; }
        public void setWarrantyTerms(String warrantyTerms) { this.warrantyTerms = warrantyTerms; }
        public String getOtherTerms() { return otherTerms; }
        public void setOtherTerms(String otherTerms) { this.otherTerms = otherTerms; }
        public String getRemarks() { return remarks; }
        public void setRemarks(String remarks) { this.remarks = remarks; }
        public List<QuoteItemRequest> getItems() { return items; }
        public void setItems(List<QuoteItemRequest> items) { this.items = items; }
    }

    public record SubmitRequest(
            @Size(max = 1000, message = "提交说明不能超过1000个字符") String comment,
            Integer version)
    {
    }

    public record ApproveRequest(
            Long approverEmployeeId,
            @Size(max = 1000, message = "审批意见不能超过1000个字符") String comment,
            Integer version)
    {
    }

    public record RejectRequest(
            @NotBlank(message = "驳回原因不能为空")
            @Size(max = 1000, message = "驳回原因不能超过1000个字符") String rejectReason,
            Long approverEmployeeId,
            Integer version)
    {
    }

    public record ActivateRequest(
            Long signedContractFileId,
            @JsonFormat(pattern = "yyyy-MM-dd") LocalDate signedDate,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime signedAt,
            @JsonFormat(pattern = "yyyy-MM-dd") LocalDate effectiveDate,
            Integer version)
    {
    }

    public static class ChangeItemRequest
    {
        @NotBlank(message = "变更操作不能为空")
        private String changeAction;

        private Long contractItemId;

        private Long newProductId;

        @Size(max = 64, message = "产品编码不能超过64个字符")
        private String newProductCode;

        @Size(max = 200, message = "产品名称不能超过200个字符")
        private String newProductName;

        @Size(max = 500, message = "产品规格不能超过500个字符")
        private String newSpecification;

        @Size(max = 32, message = "计量单位不能超过32个字符")
        private String newUnitCode;

        @DecimalMin(value = "0", inclusive = false, message = "变更后数量必须大于0")
        private BigDecimal newQuantity;

        @DecimalMin(value = "0", message = "变更后单价不能为负数")
        private BigDecimal newUnitPrice;

        @DecimalMin(value = "0", message = "折扣系数不能小于0")
        @DecimalMax(value = "1", message = "折扣系数不能大于1")
        private BigDecimal newDiscountRate;

        @DecimalMin(value = "0", message = "税率不能小于0")
        @DecimalMax(value = "1", message = "税率不能大于1")
        private BigDecimal newTaxRate;

        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate newDeliveryDate;

        @Size(max = 500, message = "变更说明不能超过500个字符")
        private String remarks;

        public String getChangeAction() { return changeAction; }
        public void setChangeAction(String changeAction) { this.changeAction = changeAction; }
        public Long getContractItemId() { return contractItemId; }
        public void setContractItemId(Long contractItemId) { this.contractItemId = contractItemId; }
        public Long getNewProductId() { return newProductId; }
        public void setNewProductId(Long newProductId) { this.newProductId = newProductId; }
        public String getNewProductCode() { return newProductCode; }
        public void setNewProductCode(String newProductCode) { this.newProductCode = newProductCode; }
        public String getNewProductName() { return newProductName; }
        public void setNewProductName(String newProductName) { this.newProductName = newProductName; }
        public String getNewSpecification() { return newSpecification; }
        public void setNewSpecification(String newSpecification) { this.newSpecification = newSpecification; }
        public String getNewUnitCode() { return newUnitCode; }
        public void setNewUnitCode(String newUnitCode) { this.newUnitCode = newUnitCode; }
        public BigDecimal getNewQuantity() { return newQuantity; }
        public void setNewQuantity(BigDecimal newQuantity) { this.newQuantity = newQuantity; }
        public BigDecimal getNewUnitPrice() { return newUnitPrice; }
        public void setNewUnitPrice(BigDecimal newUnitPrice) { this.newUnitPrice = newUnitPrice; }
        public BigDecimal getNewDiscountRate() { return newDiscountRate; }
        public void setNewDiscountRate(BigDecimal newDiscountRate) { this.newDiscountRate = newDiscountRate; }
        public BigDecimal getNewTaxRate() { return newTaxRate; }
        public void setNewTaxRate(BigDecimal newTaxRate) { this.newTaxRate = newTaxRate; }
        public LocalDate getNewDeliveryDate() { return newDeliveryDate; }
        public void setNewDeliveryDate(LocalDate newDeliveryDate) { this.newDeliveryDate = newDeliveryDate; }
        public String getRemarks() { return remarks; }
        public void setRemarks(String remarks) { this.remarks = remarks; }
    }

    public static class ChangeCreateRequest
    {
        private Integer version;

        @NotBlank(message = "变更类型不能为空")
        @Size(max = 32, message = "变更类型不能超过32个字符")
        private String changeType;

        @NotBlank(message = "变更标题不能为空")
        @Size(max = 200, message = "变更标题不能超过200个字符")
        private String changeTitle;

        @NotBlank(message = "变更原因不能为空")
        @Size(max = 1000, message = "变更原因不能超过1000个字符")
        private String changeReason;

        @Size(max = 12, message = "变更后币种不能超过12个字符")
        private String newCurrencyCode;

        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate effectiveDate;

        @Size(max = 1000, message = "变更备注不能超过1000个字符")
        private String remarks;

        @NotEmpty(message = "变更明细不能为空")
        @Valid
        private List<ChangeItemRequest> items;

        public Integer getVersion() { return version; }
        public void setVersion(Integer version) { this.version = version; }
        public String getChangeType() { return changeType; }
        public void setChangeType(String changeType) { this.changeType = changeType; }
        public String getChangeTitle() { return changeTitle; }
        public void setChangeTitle(String changeTitle) { this.changeTitle = changeTitle; }
        public String getChangeReason() { return changeReason; }
        public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
        public String getNewCurrencyCode() { return newCurrencyCode; }
        public void setNewCurrencyCode(String newCurrencyCode) { this.newCurrencyCode = newCurrencyCode; }
        public LocalDate getEffectiveDate() { return effectiveDate; }
        public void setEffectiveDate(LocalDate effectiveDate) { this.effectiveDate = effectiveDate; }
        public String getRemarks() { return remarks; }
        public void setRemarks(String remarks) { this.remarks = remarks; }
        public List<ChangeItemRequest> getItems() { return items; }
        public void setItems(List<ChangeItemRequest> items) { this.items = items; }
    }

    public record ChangeApplyRequest(
            Integer version,
            Integer contractVersion,
            Integer changeVersion)
    {
    }
}
