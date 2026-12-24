package com.bory.crm.quote.dto;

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
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 销售报价请求 DTO 集合。
 */
public final class CrmQuoteDtos
{
    private CrmQuoteDtos()
    {
    }

    /**
     * 报价分页查询对象。
     */
    public static class Query extends BaseEntity
    {
        private static final long serialVersionUID = 1L;

        private String keyword;

        private String quoteNo;

        private Long customerId;

        private String customerName;

        private Long ownerEmployeeId;

        private Long deptId;

        private String quoteStatus;

        private String versionStatus;

        @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime createTimeFrom;

        @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime createTimeTo;

        public String getKeyword()
        {
            return keyword;
        }

        public void setKeyword(String keyword)
        {
            this.keyword = keyword;
        }

        public String getQuoteNo()
        {
            return quoteNo;
        }

        public void setQuoteNo(String quoteNo)
        {
            this.quoteNo = quoteNo;
        }

        public Long getCustomerId()
        {
            return customerId;
        }

        public void setCustomerId(Long customerId)
        {
            this.customerId = customerId;
        }

        public String getCustomerName()
        {
            return customerName;
        }

        public void setCustomerName(String customerName)
        {
            this.customerName = customerName;
        }

        public Long getOwnerEmployeeId()
        {
            return ownerEmployeeId;
        }

        public void setOwnerEmployeeId(Long ownerEmployeeId)
        {
            this.ownerEmployeeId = ownerEmployeeId;
        }

        public Long getDeptId()
        {
            return deptId;
        }

        public void setDeptId(Long deptId)
        {
            this.deptId = deptId;
        }

        public String getQuoteStatus()
        {
            return quoteStatus;
        }

        public void setQuoteStatus(String quoteStatus)
        {
            this.quoteStatus = quoteStatus;
        }

        public String getVersionStatus()
        {
            return versionStatus;
        }

        public void setVersionStatus(String versionStatus)
        {
            this.versionStatus = versionStatus;
        }

        public LocalDateTime getCreateTimeFrom()
        {
            return createTimeFrom;
        }

        public void setCreateTimeFrom(LocalDateTime createTimeFrom)
        {
            this.createTimeFrom = createTimeFrom;
        }

        public LocalDateTime getCreateTimeTo()
        {
            return createTimeTo;
        }

        public void setCreateTimeTo(LocalDateTime createTimeTo)
        {
            this.createTimeTo = createTimeTo;
        }
    }

    /**
     * 报价明细输入。
     */
    public record ItemInput(
            @Min(value = 1, message = "明细行号必须从1开始连续") Integer lineNo,
            @Min(value = 0, message = "明细排序号不能为负数") Integer sortOrder,
            Long productId,
            @NotBlank(message = "产品编码不能为空") @Size(max = 64, message = "产品编码不能超过64个字符") String productCode,
            @NotBlank(message = "产品名称不能为空") @Size(max = 200, message = "产品名称不能超过200个字符") String productName,
            @Size(max = 500, message = "产品规格不能超过500个字符") String specification,
            @NotBlank(message = "计量单位不能为空") @Size(max = 32, message = "计量单位不能超过32个字符") String unitCode,
            @NotNull(message = "报价数量不能为空") @DecimalMin(value = "0.000001", message = "报价数量必须大于0") BigDecimal quantity,
            @NotNull(message = "报价单价不能为空") @DecimalMin(value = "0", message = "报价单价不能为负数") BigDecimal unitPrice,
            @DecimalMin(value = "0", message = "折扣系数必须在0到1之间") @DecimalMax(value = "1", message = "折扣系数必须在0到1之间") BigDecimal discountRate,
            @DecimalMin(value = "0", message = "税率必须在0到1之间") @DecimalMax(value = "1", message = "税率必须在0到1之间") BigDecimal taxRate,
            @Size(max = 500, message = "明细备注不能超过500个字符") String remarks)
    {
    }

    /**
     * 新建报价请求（同时创建 V1 草稿版本与明细）。
     */
    public record CreateRequest(
            @NotNull(message = "报价客户不能为空") Long customerId,
            Long contactId,
            @NotNull(message = "报价负责人不能为空") Long ownerEmployeeId,
            Long deptId,
            Long sourceActivityId,
            @NotBlank(message = "币种不能为空") @Size(max = 12, message = "币种不能超过12个字符") String currencyCode,
            @DecimalMin(value = "0", message = "汇率不能为负数") BigDecimal exchangeRate,
            @Min(value = 0, message = "含税标识仅支持0或1") @Max(value = 1, message = "含税标识仅支持0或1") Integer taxIncluded,
            @JsonFormat(pattern = "yyyy-MM-dd") LocalDate validFrom,
            @JsonFormat(pattern = "yyyy-MM-dd") LocalDate validUntil,
            @Size(max = 500, message = "收货地址不能超过500个字符") String shippingAddressSnapshot,
            @Size(max = 1000, message = "付款条款不能超过1000个字符") String paymentTerms,
            @Size(max = 1000, message = "交付条款不能超过1000个字符") String deliveryTerms,
            @JsonFormat(pattern = "yyyy-MM-dd") LocalDate deliveryDate,
            @Size(max = 1000, message = "保固条款不能超过1000个字符") String warrantyTerms,
            String otherTerms,
            @Size(max = 500, message = "修改原因不能超过500个字符") String revisionReason,
            @Size(max = 1000, message = "报价备注不能超过1000个字符") String remarks,
            Long quoteFileId,
            @Size(max = 32, message = "发送方式不能超过32个字符") String sendMethod,
            @Size(max = 500, message = "发送说明不能超过500个字符") String sendRemark,
            @NotEmpty(message = "报价明细不能为空") List<@Valid ItemInput> items)
    {
    }

    /**
     * 基于现有报价创建新草稿版本请求。字段为空时复制来源版本（当前版本）对应内容。
     */
    public record VersionCreateRequest(
            @Size(max = 12, message = "币种不能超过12个字符") String currencyCode,
            @DecimalMin(value = "0", message = "汇率不能为负数") BigDecimal exchangeRate,
            @Min(value = 0, message = "含税标识仅支持0或1") @Max(value = 1, message = "含税标识仅支持0或1") Integer taxIncluded,
            @JsonFormat(pattern = "yyyy-MM-dd") LocalDate validFrom,
            @JsonFormat(pattern = "yyyy-MM-dd") LocalDate validUntil,
            @Size(max = 500, message = "收货地址不能超过500个字符") String shippingAddressSnapshot,
            @Size(max = 1000, message = "付款条款不能超过1000个字符") String paymentTerms,
            @Size(max = 1000, message = "交付条款不能超过1000个字符") String deliveryTerms,
            @JsonFormat(pattern = "yyyy-MM-dd") LocalDate deliveryDate,
            @Size(max = 1000, message = "保固条款不能超过1000个字符") String warrantyTerms,
            String otherTerms,
            @Size(max = 500, message = "修改原因不能超过500个字符") String revisionReason,
            Long quoteFileId,
            @Size(max = 32, message = "发送方式不能超过32个字符") String sendMethod,
            @Size(max = 500, message = "发送说明不能超过500个字符") String sendRemark,
            List<@Valid ItemInput> items)
    {
        public static VersionCreateRequest empty()
        {
            return new VersionCreateRequest(null, null, null, null, null, null, null, null, null, null, null,
                    null, null, null, null, null);
        }
    }

    /**
     * 修改草稿版本请求（全量替换版本内容与明细，携带乐观锁 version）。
     */
    public record VersionUpdateRequest(
            @NotBlank(message = "币种不能为空") @Size(max = 12, message = "币种不能超过12个字符") String currencyCode,
            @DecimalMin(value = "0", message = "汇率不能为负数") BigDecimal exchangeRate,
            @Min(value = 0, message = "含税标识仅支持0或1") @Max(value = 1, message = "含税标识仅支持0或1") Integer taxIncluded,
            @JsonFormat(pattern = "yyyy-MM-dd") LocalDate validFrom,
            @JsonFormat(pattern = "yyyy-MM-dd") LocalDate validUntil,
            @Size(max = 500, message = "收货地址不能超过500个字符") String shippingAddressSnapshot,
            @Size(max = 1000, message = "付款条款不能超过1000个字符") String paymentTerms,
            @Size(max = 1000, message = "交付条款不能超过1000个字符") String deliveryTerms,
            @JsonFormat(pattern = "yyyy-MM-dd") LocalDate deliveryDate,
            @Size(max = 1000, message = "保固条款不能超过1000个字符") String warrantyTerms,
            String otherTerms,
            @Size(max = 500, message = "修改原因不能超过500个字符") String revisionReason,
            Long quoteFileId,
            @Size(max = 32, message = "发送方式不能超过32个字符") String sendMethod,
            @Size(max = 500, message = "发送说明不能超过500个字符") String sendRemark,
            @NotEmpty(message = "报价明细不能为空") List<@Valid ItemInput> items,
            @NotNull(message = "版本号不能为空") Integer version)
    {
    }

    /**
     * 提交报价版本请求。
     */
    public record SubmitRequest(
            @Size(max = 1000, message = "审批意见不能超过1000个字符") String approvalComment)
    {
    }

    /**
     * 客户确认报价版本请求。
     */
    public record ConfirmRequest(
            @Size(max = 1000, message = "确认说明不能超过1000个字符") String remark)
    {
    }

    /**
     * 拒绝报价版本请求。
     */
    public record RejectRequest(
            @NotBlank(message = "拒绝原因不能为空") @Size(max = 1000, message = "拒绝原因不能超过1000个字符") String reason)
    {
    }
}
