package com.bory.crm.invoice.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.common.core.domain.BaseEntity;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * CRM-06 发票管理请求与查询对象（接口字段口径以 20261222_crm_06_invoice.sql 为准）。
 */
public final class CrmInvoiceDtos
{
    private CrmInvoiceDtos()
    {
    }

    /**
     * 开票申请分页查询。
     */
    public static class Query extends BaseEntity
    {
        private static final long serialVersionUID = 1L;

        private String keyword;
        private String applicationNo;
        private Long customerId;
        private Long contractId;
        private String applicationType;
        private String invoiceType;
        private String invoiceTitleType;
        private String applicationStatus;
        private String currencyCode;
        private Long ownerEmployeeId;

        @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime submittedFrom;

        @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime submittedTo;

        public String getKeyword() { return keyword; }
        public void setKeyword(String keyword) { this.keyword = keyword; }
        public String getApplicationNo() { return applicationNo; }
        public void setApplicationNo(String applicationNo) { this.applicationNo = applicationNo; }
        public Long getCustomerId() { return customerId; }
        public void setCustomerId(Long customerId) { this.customerId = customerId; }
        public Long getContractId() { return contractId; }
        public void setContractId(Long contractId) { this.contractId = contractId; }
        public String getApplicationType() { return applicationType; }
        public void setApplicationType(String applicationType) { this.applicationType = applicationType; }
        public String getInvoiceType() { return invoiceType; }
        public void setInvoiceType(String invoiceType) { this.invoiceType = invoiceType; }
        public String getInvoiceTitleType() { return invoiceTitleType; }
        public void setInvoiceTitleType(String invoiceTitleType) { this.invoiceTitleType = invoiceTitleType; }
        public String getApplicationStatus() { return applicationStatus; }
        public void setApplicationStatus(String applicationStatus) { this.applicationStatus = applicationStatus; }
        public String getCurrencyCode() { return currencyCode; }
        public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
        public Long getOwnerEmployeeId() { return ownerEmployeeId; }
        public void setOwnerEmployeeId(Long ownerEmployeeId) { this.ownerEmployeeId = ownerEmployeeId; }
        public LocalDateTime getSubmittedFrom() { return submittedFrom; }
        public void setSubmittedFrom(LocalDateTime submittedFrom) { this.submittedFrom = submittedFrom; }
        public LocalDateTime getSubmittedTo() { return submittedTo; }
        public void setSubmittedTo(LocalDateTime submittedTo) { this.submittedTo = submittedTo; }
    }

    /**
     * 开票申请明细输入：不接收前端传入的金额/税额/行号，由服务端计算与编号。
     */
    public record ItemInput(
            Long productId,
            @Size(max = 64, message = "产品编码不能超过64个字符") String productCode,
            @NotBlank(message = "商品名称不能为空") @Size(max = 200, message = "商品名称不能超过200个字符") String productName,
            @Size(max = 500, message = "规格型号不能超过500个字符") String specification,
            @Size(max = 32, message = "单位不能超过32个字符") String unitCode,
            @NotNull(message = "数量不能为空")
            @DecimalMin(value = "0", inclusive = false, message = "数量必须大于0")
            @Digits(integer = 14, fraction = 6, message = "数量最多14位整数、6位小数") BigDecimal quantity,
            @NotNull(message = "单价不能为空")
            @DecimalMin(value = "0", message = "单价不能为负数")
            @Digits(integer = 14, fraction = 6, message = "单价最多14位整数、6位小数") BigDecimal unitPrice,
            @NotNull(message = "税率不能为空")
            @DecimalMin(value = "0", message = "税率必须在0到1之间")
            @DecimalMax(value = "1", message = "税率必须在0到1之间")
            @Digits(integer = 3, fraction = 6, message = "税率最多3位整数、6位小数") BigDecimal taxRate,
            @Size(max = 64, message = "税务商品分类编码不能超过64个字符") String invoiceItemCategory,
            @Size(max = 500, message = "明细备注不能超过500个字符") String remarks)
    {
    }

    /**
     * 创建/修改开票申请（含开票资料快照与明细行）。
     */
    public record SaveRequest(
            @NotNull(message = "客户不能为空") Long customerId,
            @NotNull(message = "合同不能为空") Long contractId,
            @Size(max = 24, message = "申请类型不能超过24个字符") String applicationType,
            Long originalInvoiceId,
            @Size(max = 200, message = "客户名称快照不能超过200个字符") String customerNameSnapshot,
            @Size(max = 64, message = "纳税人识别号快照不能超过64个字符") String taxpayerNoSnapshot,
            @Size(max = 500, message = "开票地址快照不能超过500个字符") String invoiceAddressSnapshot,
            @Size(max = 64, message = "开票电话快照不能超过64个字符") String invoicePhoneSnapshot,
            @Size(max = 200, message = "开户银行快照不能超过200个字符") String bankNameSnapshot,
            @Size(max = 100, message = "银行账号快照不能超过100个字符") String bankAccountSnapshot,
            @NotBlank(message = "发票类型不能为空") @Size(max = 32, message = "发票类型不能超过32个字符") String invoiceType,
            @Size(max = 24, message = "抬头类型不能超过24个字符") String invoiceTitleType,
            @NotBlank(message = "币种不能为空") @Size(max = 12, message = "币种不能超过12个字符") String currencyCode,
            @Min(value = 0, message = "含税标识仅支持0或1") @Max(value = 1, message = "含税标识仅支持0或1") Integer taxIncluded,
            @Size(max = 1000, message = "开票原因不能超过1000个字符") String applicationReason,
            @Size(max = 1000, message = "备注不能超过1000个字符") String remarks,
            @NotEmpty(message = "开票明细不能为空") List<@Valid ItemInput> items,
            Integer version)
    {
    }

    /**
     * 提交开票申请请求。
     */
    public record SubmitRequest(@NotNull(message = "版本号不能为空") Integer version)
    {
    }

    /**
     * 审批通过请求。
     */
    public record ApproveRequest(
            @Size(max = 1000, message = "审批意见不能超过1000个字符") String approvalComment,
            Long approverEmployeeId,
            @NotNull(message = "版本号不能为空") Integer version)
    {
    }

    /**
     * 审批驳回请求（驳回原因必填）。
     */
    public record RejectRequest(
            @NotBlank(message = "驳回原因不能为空")
            @Size(max = 1000, message = "驳回原因不能超过1000个字符") String rejectReason,
            Long approverEmployeeId,
            @NotNull(message = "版本号不能为空") Integer version)
    {
    }

    /**
     * ERP 发票同步记录只读分页查询。
     */
    public static class SyncQuery extends BaseEntity
    {
        private static final long serialVersionUID = 1L;

        private String keyword;
        private Long applicationId;
        private Long contractId;
        private Long customerId;
        private String invoiceNumber;
        private String invoiceCode;
        private String invoiceType;
        private String invoiceDirection;
        private String invoiceStatus;
        private String syncStatus;
        private String sourceSystem;
        private String erpDocumentId;
        private String erpDocumentCode;
        private String originalErpInvoiceId;
        private String redErpInvoiceId;
        private Long ownerEmployeeId;

        @DateTimeFormat(pattern = "yyyy-MM-dd")
        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate invoiceDateFrom;

        @DateTimeFormat(pattern = "yyyy-MM-dd")
        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate invoiceDateTo;

        public String getKeyword() { return keyword; }
        public void setKeyword(String keyword) { this.keyword = keyword; }
        public Long getApplicationId() { return applicationId; }
        public void setApplicationId(Long applicationId) { this.applicationId = applicationId; }
        public Long getContractId() { return contractId; }
        public void setContractId(Long contractId) { this.contractId = contractId; }
        public Long getCustomerId() { return customerId; }
        public void setCustomerId(Long customerId) { this.customerId = customerId; }
        public String getInvoiceNumber() { return invoiceNumber; }
        public void setInvoiceNumber(String invoiceNumber) { this.invoiceNumber = invoiceNumber; }
        public String getInvoiceCode() { return invoiceCode; }
        public void setInvoiceCode(String invoiceCode) { this.invoiceCode = invoiceCode; }
        public String getInvoiceType() { return invoiceType; }
        public void setInvoiceType(String invoiceType) { this.invoiceType = invoiceType; }
        public String getInvoiceDirection() { return invoiceDirection; }
        public void setInvoiceDirection(String invoiceDirection) { this.invoiceDirection = invoiceDirection; }
        public String getInvoiceStatus() { return invoiceStatus; }
        public void setInvoiceStatus(String invoiceStatus) { this.invoiceStatus = invoiceStatus; }
        public String getSyncStatus() { return syncStatus; }
        public void setSyncStatus(String syncStatus) { this.syncStatus = syncStatus; }
        public String getSourceSystem() { return sourceSystem; }
        public void setSourceSystem(String sourceSystem) { this.sourceSystem = sourceSystem; }
        public String getErpDocumentId() { return erpDocumentId; }
        public void setErpDocumentId(String erpDocumentId) { this.erpDocumentId = erpDocumentId; }
        public String getErpDocumentCode() { return erpDocumentCode; }
        public void setErpDocumentCode(String erpDocumentCode) { this.erpDocumentCode = erpDocumentCode; }
        public String getOriginalErpInvoiceId() { return originalErpInvoiceId; }
        public void setOriginalErpInvoiceId(String originalErpInvoiceId) { this.originalErpInvoiceId = originalErpInvoiceId; }
        public String getRedErpInvoiceId() { return redErpInvoiceId; }
        public void setRedErpInvoiceId(String redErpInvoiceId) { this.redErpInvoiceId = redErpInvoiceId; }
        public Long getOwnerEmployeeId() { return ownerEmployeeId; }
        public void setOwnerEmployeeId(Long ownerEmployeeId) { this.ownerEmployeeId = ownerEmployeeId; }
        public LocalDate getInvoiceDateFrom() { return invoiceDateFrom; }
        public void setInvoiceDateFrom(LocalDate invoiceDateFrom) { this.invoiceDateFrom = invoiceDateFrom; }
        public LocalDate getInvoiceDateTo() { return invoiceDateTo; }
        public void setInvoiceDateTo(LocalDate invoiceDateTo) { this.invoiceDateTo = invoiceDateTo; }
    }

    /**
     * 发票业务关联同步只读分页查询。
     */
    public static class RelationQuery extends BaseEntity
    {
        private static final long serialVersionUID = 1L;

        private String keyword;
        private Long invoiceSyncId;
        private String erpInvoiceId;
        private String erpInvoiceItemId;
        private String erpReceivableId;
        private String erpReceivableItemId;
        private String erpDocumentId;
        private Long contractId;
        private Long receivablePlanId;
        private Long customerId;
        private String syncStatus;
        private String sourceSystem;
        private String bizType;
        private Long ownerEmployeeId;

        public String getKeyword() { return keyword; }
        public void setKeyword(String keyword) { this.keyword = keyword; }
        public Long getInvoiceSyncId() { return invoiceSyncId; }
        public void setInvoiceSyncId(Long invoiceSyncId) { this.invoiceSyncId = invoiceSyncId; }
        public String getErpInvoiceId() { return erpInvoiceId; }
        public void setErpInvoiceId(String erpInvoiceId) { this.erpInvoiceId = erpInvoiceId; }
        public String getErpInvoiceItemId() { return erpInvoiceItemId; }
        public void setErpInvoiceItemId(String erpInvoiceItemId) { this.erpInvoiceItemId = erpInvoiceItemId; }
        public String getErpReceivableId() { return erpReceivableId; }
        public void setErpReceivableId(String erpReceivableId) { this.erpReceivableId = erpReceivableId; }
        public String getErpReceivableItemId() { return erpReceivableItemId; }
        public void setErpReceivableItemId(String erpReceivableItemId) { this.erpReceivableItemId = erpReceivableItemId; }
        public String getErpDocumentId() { return erpDocumentId; }
        public void setErpDocumentId(String erpDocumentId) { this.erpDocumentId = erpDocumentId; }
        public Long getContractId() { return contractId; }
        public void setContractId(Long contractId) { this.contractId = contractId; }
        public Long getReceivablePlanId() { return receivablePlanId; }
        public void setReceivablePlanId(Long receivablePlanId) { this.receivablePlanId = receivablePlanId; }
        public Long getCustomerId() { return customerId; }
        public void setCustomerId(Long customerId) { this.customerId = customerId; }
        public String getSyncStatus() { return syncStatus; }
        public void setSyncStatus(String syncStatus) { this.syncStatus = syncStatus; }
        public String getSourceSystem() { return sourceSystem; }
        public void setSourceSystem(String sourceSystem) { this.sourceSystem = sourceSystem; }
        public String getBizType() { return bizType; }
        public void setBizType(String bizType) { this.bizType = bizType; }
        public Long getOwnerEmployeeId() { return ownerEmployeeId; }
        public void setOwnerEmployeeId(Long ownerEmployeeId) { this.ownerEmployeeId = ownerEmployeeId; }
    }
}
