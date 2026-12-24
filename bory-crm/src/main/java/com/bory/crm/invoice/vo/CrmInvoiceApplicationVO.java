package com.bory.crm.invoice.vo;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.invoice.domain.CrmInvoiceApplication;
import com.bory.crm.invoice.domain.CrmInvoiceApproval;
import com.bory.crm.invoice.domain.CrmInvoiceApplicationItem;

/**
 * 开票申请 VO：列表仅返回主表字段；详情/写操作返回主表、明细与审批记录。
 */
public record CrmInvoiceApplicationVO(
        Long id,
        String applicationNo,
        Long companyId,
        Long customerId,
        Long contractId,
        String applicationType,
        Long originalInvoiceId,
        String customerNameSnapshot,
        String taxpayerNoSnapshot,
        String invoiceAddressSnapshot,
        String invoicePhoneSnapshot,
        String bankNameSnapshot,
        String bankAccountSnapshot,
        String invoiceType,
        String invoiceTitleType,
        String currencyCode,
        Integer taxIncluded,
        BigDecimal untaxedAmount,
        BigDecimal taxAmount,
        BigDecimal totalAmount,
        String applicationReason,
        String applicationStatus,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime submittedAt,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime erpSubmittedAt,
        String remarks,
        Long createBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createTime,
        Long updateBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime updateTime,
        Integer version,
        List<CrmInvoiceApplicationItemVO> items,
        List<CrmInvoiceApprovalVO> approvals)
{
    public static CrmInvoiceApplicationVO from(CrmInvoiceApplication e)
    {
        return from(e, List.of(), List.of());
    }

    public static CrmInvoiceApplicationVO from(CrmInvoiceApplication e, List<CrmInvoiceApplicationItem> items,
            List<CrmInvoiceApproval> approvals)
    {
        if (e == null)
        {
            return null;
        }
        List<CrmInvoiceApplicationItemVO> itemVOs = items == null ? List.of()
                : items.stream().map(CrmInvoiceApplicationItemVO::from).toList();
        List<CrmInvoiceApprovalVO> approvalVOs = approvals == null ? List.of()
                : approvals.stream().map(CrmInvoiceApprovalVO::from).toList();
        return new CrmInvoiceApplicationVO(e.getId(), e.getApplicationNo(), e.getCompanyId(), e.getCustomerId(),
                e.getContractId(), e.getApplicationType(), e.getOriginalInvoiceId(), e.getCustomerNameSnapshot(),
                e.getTaxpayerNoSnapshot(), e.getInvoiceAddressSnapshot(), e.getInvoicePhoneSnapshot(),
                e.getBankNameSnapshot(), e.getBankAccountSnapshot(), e.getInvoiceType(), e.getInvoiceTitleType(),
                e.getCurrencyCode(), e.getTaxIncluded(), e.getUntaxedAmount(), e.getTaxAmount(), e.getTotalAmount(),
                e.getApplicationReason(), e.getApplicationStatus(), e.getSubmittedAt(), e.getErpSubmittedAt(),
                e.getRemarks(), e.getCreateBy(), e.getCreateTime(), e.getUpdateBy(), e.getUpdateTime(),
                e.getVersion(), itemVOs, approvalVOs);
    }
}
