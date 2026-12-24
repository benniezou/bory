package com.bory.crm.receivable.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * CRM-05 应收与回款请求与查询对象。
 */
public final class CrmReceivableDtos
{
    private CrmReceivableDtos()
    {
    }

    /** 应收计划分页查询。 */
    public static class PlanQuery extends BaseEntity
    {
        private static final long serialVersionUID = 1L;

        private String keyword;
        private String planNo;
        private Long customerId;
        private Long contractId;
        private String planStatus;
        /** 是否已同步 ERP：1 已同步，0 未同步。 */
        private Integer erpSynced;

        @DateTimeFormat(pattern = "yyyy-MM-dd")
        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate planDateFrom;

        @DateTimeFormat(pattern = "yyyy-MM-dd")
        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate planDateTo;

        public String getKeyword() { return keyword; }
        public void setKeyword(String keyword) { this.keyword = keyword; }
        public String getPlanNo() { return planNo; }
        public void setPlanNo(String planNo) { this.planNo = planNo; }
        public Long getCustomerId() { return customerId; }
        public void setCustomerId(Long customerId) { this.customerId = customerId; }
        public Long getContractId() { return contractId; }
        public void setContractId(Long contractId) { this.contractId = contractId; }
        public String getPlanStatus() { return planStatus; }
        public void setPlanStatus(String planStatus) { this.planStatus = planStatus; }
        public Integer getErpSynced() { return erpSynced; }
        public void setErpSynced(Integer erpSynced) { this.erpSynced = erpSynced; }
        public LocalDate getPlanDateFrom() { return planDateFrom; }
        public void setPlanDateFrom(LocalDate planDateFrom) { this.planDateFrom = planDateFrom; }
        public LocalDate getPlanDateTo() { return planDateTo; }
        public void setPlanDateTo(LocalDate planDateTo) { this.planDateTo = planDateTo; }
    }

    /** 应收计划调整分页查询。 */
    public static class AdjustmentQuery extends BaseEntity
    {
        private static final long serialVersionUID = 1L;

        private String keyword;
        private String adjustmentNo;
        private Long receivablePlanId;
        private Long contractId;
        private String adjustStatus;

        public String getKeyword() { return keyword; }
        public void setKeyword(String keyword) { this.keyword = keyword; }
        public String getAdjustmentNo() { return adjustmentNo; }
        public void setAdjustmentNo(String adjustmentNo) { this.adjustmentNo = adjustmentNo; }
        public Long getReceivablePlanId() { return receivablePlanId; }
        public void setReceivablePlanId(Long receivablePlanId) { this.receivablePlanId = receivablePlanId; }
        public Long getContractId() { return contractId; }
        public void setContractId(Long contractId) { this.contractId = contractId; }
        public String getAdjustStatus() { return adjustStatus; }
        public void setAdjustStatus(String adjustStatus) { this.adjustStatus = adjustStatus; }
    }

    /** 客户付款申报分页查询。 */
    public static class PaymentQuery extends BaseEntity
    {
        private static final long serialVersionUID = 1L;

        private String keyword;
        private String paymentNo;
        private Long customerId;
        private Long contractId;
        private Long receivablePlanId;
        private String paymentStatus;
        private String paymentMethod;

        @DateTimeFormat(pattern = "yyyy-MM-dd")
        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate paymentDateFrom;

        @DateTimeFormat(pattern = "yyyy-MM-dd")
        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate paymentDateTo;

        public String getKeyword() { return keyword; }
        public void setKeyword(String keyword) { this.keyword = keyword; }
        public String getPaymentNo() { return paymentNo; }
        public void setPaymentNo(String paymentNo) { this.paymentNo = paymentNo; }
        public Long getCustomerId() { return customerId; }
        public void setCustomerId(Long customerId) { this.customerId = customerId; }
        public Long getContractId() { return contractId; }
        public void setContractId(Long contractId) { this.contractId = contractId; }
        public Long getReceivablePlanId() { return receivablePlanId; }
        public void setReceivablePlanId(Long receivablePlanId) { this.receivablePlanId = receivablePlanId; }
        public String getPaymentStatus() { return paymentStatus; }
        public void setPaymentStatus(String paymentStatus) { this.paymentStatus = paymentStatus; }
        public String getPaymentMethod() { return paymentMethod; }
        public void setPaymentMethod(String paymentMethod) { this.paymentMethod = paymentMethod; }
        public LocalDate getPaymentDateFrom() { return paymentDateFrom; }
        public void setPaymentDateFrom(LocalDate paymentDateFrom) { this.paymentDateFrom = paymentDateFrom; }
        public LocalDate getPaymentDateTo() { return paymentDateTo; }
        public void setPaymentDateTo(LocalDate paymentDateTo) { this.paymentDateTo = paymentDateTo; }
    }

    /** 应收催收跟进分页查询。 */
    public static class CollectionFollowupQuery extends BaseEntity
    {
        private static final long serialVersionUID = 1L;

        private String keyword;
        private String followupNo;
        private Long customerId;
        private Long contractId;
        private Long receivablePlanId;
        private Long ownerEmployeeId;
        private String followupType;
        private String followupStatus;

        @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime followupAtFrom;

        @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime followupAtTo;

        public String getKeyword() { return keyword; }
        public void setKeyword(String keyword) { this.keyword = keyword; }
        public String getFollowupNo() { return followupNo; }
        public void setFollowupNo(String followupNo) { this.followupNo = followupNo; }
        public Long getCustomerId() { return customerId; }
        public void setCustomerId(Long customerId) { this.customerId = customerId; }
        public Long getContractId() { return contractId; }
        public void setContractId(Long contractId) { this.contractId = contractId; }
        public Long getReceivablePlanId() { return receivablePlanId; }
        public void setReceivablePlanId(Long receivablePlanId) { this.receivablePlanId = receivablePlanId; }
        public Long getOwnerEmployeeId() { return ownerEmployeeId; }
        public void setOwnerEmployeeId(Long ownerEmployeeId) { this.ownerEmployeeId = ownerEmployeeId; }
        public String getFollowupType() { return followupType; }
        public void setFollowupType(String followupType) { this.followupType = followupType; }
        public String getFollowupStatus() { return followupStatus; }
        public void setFollowupStatus(String followupStatus) { this.followupStatus = followupStatus; }
        public LocalDateTime getFollowupAtFrom() { return followupAtFrom; }
        public void setFollowupAtFrom(LocalDateTime followupAtFrom) { this.followupAtFrom = followupAtFrom; }
        public LocalDateTime getFollowupAtTo() { return followupAtTo; }
        public void setFollowupAtTo(LocalDateTime followupAtTo) { this.followupAtTo = followupAtTo; }
    }

    /** 逾期应收分页查询。 */
    public static class OverdueQuery extends BaseEntity
    {
        private static final long serialVersionUID = 1L;

        private String keyword;
        private String planNo;
        private Long customerId;
        private Long contractId;

        public String getKeyword() { return keyword; }
        public void setKeyword(String keyword) { this.keyword = keyword; }
        public String getPlanNo() { return planNo; }
        public void setPlanNo(String planNo) { this.planNo = planNo; }
        public Long getCustomerId() { return customerId; }
        public void setCustomerId(Long customerId) { this.customerId = customerId; }
        public Long getContractId() { return contractId; }
        public void setContractId(Long contractId) { this.contractId = contractId; }
    }

    /** ERP 应收同步快照只读查询。 */
    public static class ReceivableSyncQuery extends BaseEntity
    {
        private static final long serialVersionUID = 1L;

        private String keyword;
        private Long customerId;
        private Long contractId;
        private String syncStatus;
        private String erpStatus;

        @DateTimeFormat(pattern = "yyyy-MM-dd")
        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate dueDateFrom;

        @DateTimeFormat(pattern = "yyyy-MM-dd")
        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate dueDateTo;

        public String getKeyword() { return keyword; }
        public void setKeyword(String keyword) { this.keyword = keyword; }
        public Long getCustomerId() { return customerId; }
        public void setCustomerId(Long customerId) { this.customerId = customerId; }
        public Long getContractId() { return contractId; }
        public void setContractId(Long contractId) { this.contractId = contractId; }
        public String getSyncStatus() { return syncStatus; }
        public void setSyncStatus(String syncStatus) { this.syncStatus = syncStatus; }
        public String getErpStatus() { return erpStatus; }
        public void setErpStatus(String erpStatus) { this.erpStatus = erpStatus; }
        public LocalDate getDueDateFrom() { return dueDateFrom; }
        public void setDueDateFrom(LocalDate dueDateFrom) { this.dueDateFrom = dueDateFrom; }
        public LocalDate getDueDateTo() { return dueDateTo; }
        public void setDueDateTo(LocalDate dueDateTo) { this.dueDateTo = dueDateTo; }
    }

    /** ERP 到账同步快照只读查询。 */
    public static class ReceiptSyncQuery extends BaseEntity
    {
        private static final long serialVersionUID = 1L;

        private String keyword;
        private Long customerId;
        private Long contractId;
        private String syncStatus;
        private String erpStatus;
        private String writeoffStatus;

        @DateTimeFormat(pattern = "yyyy-MM-dd")
        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate receiptDateFrom;

        @DateTimeFormat(pattern = "yyyy-MM-dd")
        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate receiptDateTo;

        public String getKeyword() { return keyword; }
        public void setKeyword(String keyword) { this.keyword = keyword; }
        public Long getCustomerId() { return customerId; }
        public void setCustomerId(Long customerId) { this.customerId = customerId; }
        public Long getContractId() { return contractId; }
        public void setContractId(Long contractId) { this.contractId = contractId; }
        public String getSyncStatus() { return syncStatus; }
        public void setSyncStatus(String syncStatus) { this.syncStatus = syncStatus; }
        public String getErpStatus() { return erpStatus; }
        public void setErpStatus(String erpStatus) { this.erpStatus = erpStatus; }
        public String getWriteoffStatus() { return writeoffStatus; }
        public void setWriteoffStatus(String writeoffStatus) { this.writeoffStatus = writeoffStatus; }
        public LocalDate getReceiptDateFrom() { return receiptDateFrom; }
        public void setReceiptDateFrom(LocalDate receiptDateFrom) { this.receiptDateFrom = receiptDateFrom; }
        public LocalDate getReceiptDateTo() { return receiptDateTo; }
        public void setReceiptDateTo(LocalDate receiptDateTo) { this.receiptDateTo = receiptDateTo; }
    }

    /** ERP 到账分配同步快照只读查询。 */
    public static class ReceiptAllocationSyncQuery extends BaseEntity
    {
        private static final long serialVersionUID = 1L;

        private String keyword;
        private Long customerId;
        private String erpReceiptId;
        private String erpReceivableId;
        private Long receiptSyncId;
        private Long receivableSyncId;
        private String syncStatus;

        @DateTimeFormat(pattern = "yyyy-MM-dd")
        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate allocationDateFrom;

        @DateTimeFormat(pattern = "yyyy-MM-dd")
        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate allocationDateTo;

        public String getKeyword() { return keyword; }
        public void setKeyword(String keyword) { this.keyword = keyword; }
        public Long getCustomerId() { return customerId; }
        public void setCustomerId(Long customerId) { this.customerId = customerId; }
        public String getErpReceiptId() { return erpReceiptId; }
        public void setErpReceiptId(String erpReceiptId) { this.erpReceiptId = erpReceiptId; }
        public String getErpReceivableId() { return erpReceivableId; }
        public void setErpReceivableId(String erpReceivableId) { this.erpReceivableId = erpReceivableId; }
        public Long getReceiptSyncId() { return receiptSyncId; }
        public void setReceiptSyncId(Long receiptSyncId) { this.receiptSyncId = receiptSyncId; }
        public Long getReceivableSyncId() { return receivableSyncId; }
        public void setReceivableSyncId(Long receivableSyncId) { this.receivableSyncId = receivableSyncId; }
        public String getSyncStatus() { return syncStatus; }
        public void setSyncStatus(String syncStatus) { this.syncStatus = syncStatus; }
        public LocalDate getAllocationDateFrom() { return allocationDateFrom; }
        public void setAllocationDateFrom(LocalDate allocationDateFrom) { this.allocationDateFrom = allocationDateFrom; }
        public LocalDate getAllocationDateTo() { return allocationDateTo; }
        public void setAllocationDateTo(LocalDate allocationDateTo) { this.allocationDateTo = allocationDateTo; }
    }

    /** 应收计划创建/修改请求（编号、状态、ERP 字段均由服务端控制，不接受前端决定）。 */
    public record PlanSaveRequest(
            @NotNull(message = "客户不能为空") Long customerId,
            @NotNull(message = "合同不能为空") Long contractId,
            Long contractChangeId,
            @NotNull(message = "分期期次不能为空") @Min(value = 1, message = "分期期次必须大于0") Integer installmentNo,
            @NotBlank(message = "分期名称不能为空")
            @Size(max = 100, message = "分期名称不能超过100个字符") String installmentName,
            @Size(max = 500, message = "付款条件不能超过500个字符") String paymentCondition,
            @DecimalMin(value = "0", message = "计划付款比例不能为负数")
            @DecimalMax(value = "1", message = "计划付款比例不能超过1") BigDecimal planRatio,
            @NotBlank(message = "币种不能为空") @Size(max = 12, message = "币种不能超过12个字符") String currencyCode,
            @NotNull(message = "计划应收金额不能为空")
            @DecimalMin(value = "0", inclusive = false, message = "计划应收金额必须大于0") BigDecimal planAmount,
            @NotNull(message = "计划应收日期不能为空")
            @JsonFormat(pattern = "yyyy-MM-dd") LocalDate planDate,
            @Size(max = 1000, message = "备注不能超过1000个字符") String remarks,
            Integer version)
    {
    }

    /** 应收计划调整申请（调整前金额/日期由服务端锁定计划行后快照，不接受前端传入）。 */
    public record AdjustmentCreateRequest(
            @NotNull(message = "调整后计划金额不能为空")
            @DecimalMin(value = "0", inclusive = false, message = "调整后计划金额必须大于0") BigDecimal afterAmount,
            @NotNull(message = "调整后计划日期不能为空")
            @JsonFormat(pattern = "yyyy-MM-dd") LocalDate afterDate,
            @NotBlank(message = "调整原因不能为空")
            @Size(max = 1000, message = "调整原因不能超过1000个字符") String adjustReason,
            Long contractChangeId)
    {
    }

    /**
     * 调整审批请求：approved 为空视为同意；false 为驳回。
     * DDL 仅有 approved_by / approved_at，无审批意见列，审批意见不落库。
     */
    public record AdjustmentApproveRequest(Boolean approved, Integer version)
    {
    }

    /** 客户付款申报请求（申报状态、核实字段、ERP 关联均由服务端控制）。 */
    public record PaymentRecordRequest(
            @NotNull(message = "客户不能为空") Long customerId,
            @NotNull(message = "合同不能为空") Long contractId,
            Long receivablePlanId,
            @NotNull(message = "付款日期不能为空")
            @JsonFormat(pattern = "yyyy-MM-dd") LocalDate paymentDate,
            @NotNull(message = "付款金额不能为空")
            @DecimalMin(value = "0", inclusive = false, message = "付款金额必须大于0") BigDecimal paymentAmount,
            @NotBlank(message = "付款币种不能为空")
            @Size(max = 12, message = "币种不能超过12个字符") String currencyCode,
            @Size(max = 200, message = "付款方名称不能超过200个字符") String payerName,
            @Size(max = 100, message = "付款参考号不能超过100个字符") String paymentReference,
            @Size(max = 32, message = "付款方式不能超过32个字符") String paymentMethod,
            @Size(max = 1000, message = "备注不能超过1000个字符") String remarks)
    {
    }

    /** 催收跟进创建请求（跟进状态、编号、ERP 应收单号均由服务端控制）。 */
    public record CollectionFollowupCreateRequest(
            @NotNull(message = "客户不能为空") Long customerId,
            @NotNull(message = "合同不能为空") Long contractId,
            Long receivablePlanId,
            @NotNull(message = "跟进负责人不能为空") Long ownerEmployeeId,
            @NotBlank(message = "跟进方式不能为空")
            @Size(max = 24, message = "跟进方式不能超过24个字符") String followupType,
            @NotNull(message = "跟进时间不能为空")
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime followupAt,
            @Size(max = 100, message = "联系人不能超过100个字符") String contactPerson,
            @NotBlank(message = "跟进结果不能为空")
            @Size(max = 2000, message = "跟进结果不能超过2000个字符") String followupResult,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime nextFollowupAt,
            @Size(max = 1000, message = "备注不能超过1000个字符") String remarks)
    {
    }
}
