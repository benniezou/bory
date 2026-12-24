package com.bory.crm.invoice.domain;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.common.domain.CrmMainEntity;

/**
 * CRM-06 ERP 发票业务关联同步，字段严格对应 crm_invoice_relation_sync（含 version）。
 */
@TableName("crm_invoice_relation_sync")
public class CrmInvoiceRelationSync extends CrmMainEntity
{
    private static final long serialVersionUID = 1L;

    @TableField("source_system")
    private String sourceSystem;

    @TableField("source_company_id")
    private Long sourceCompanyId;

    @TableField("erp_document_id")
    private String erpDocumentId;

    @TableField(value = "invoice_sync_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long invoiceSyncId;

    @TableField("erp_invoice_id")
    private String erpInvoiceId;

    @TableField(value = "erp_invoice_item_id", updateStrategy = FieldStrategy.ALWAYS)
    private String erpInvoiceItemId;

    @TableField(value = "erp_receivable_id", updateStrategy = FieldStrategy.ALWAYS)
    private String erpReceivableId;

    @TableField(value = "erp_receivable_item_id", updateStrategy = FieldStrategy.ALWAYS)
    private String erpReceivableItemId;

    @TableField(value = "contract_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long contractId;

    @TableField(value = "receivable_plan_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long receivablePlanId;

    @TableField("customer_id")
    private Long customerId;

    @TableField("currency_code")
    private String currencyCode;

    @TableField("relation_amount")
    private BigDecimal relationAmount;

    @TableField("sync_status")
    private String syncStatus;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "last_sync_time", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime lastSyncTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "source_updated_at", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime sourceUpdatedAt;

    public String getSourceSystem() { return sourceSystem; }
    public void setSourceSystem(String sourceSystem) { this.sourceSystem = sourceSystem; }
    public Long getSourceCompanyId() { return sourceCompanyId; }
    public void setSourceCompanyId(Long sourceCompanyId) { this.sourceCompanyId = sourceCompanyId; }
    public String getErpDocumentId() { return erpDocumentId; }
    public void setErpDocumentId(String erpDocumentId) { this.erpDocumentId = erpDocumentId; }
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
    public Long getContractId() { return contractId; }
    public void setContractId(Long contractId) { this.contractId = contractId; }
    public Long getReceivablePlanId() { return receivablePlanId; }
    public void setReceivablePlanId(Long receivablePlanId) { this.receivablePlanId = receivablePlanId; }
    public Long getCustomerId() { return customerId; }
    public void setCustomerId(Long customerId) { this.customerId = customerId; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public BigDecimal getRelationAmount() { return relationAmount; }
    public void setRelationAmount(BigDecimal relationAmount) { this.relationAmount = relationAmount; }
    public String getSyncStatus() { return syncStatus; }
    public void setSyncStatus(String syncStatus) { this.syncStatus = syncStatus; }
    public LocalDateTime getLastSyncTime() { return lastSyncTime; }
    public void setLastSyncTime(LocalDateTime lastSyncTime) { this.lastSyncTime = lastSyncTime; }
    public LocalDateTime getSourceUpdatedAt() { return sourceUpdatedAt; }
    public void setSourceUpdatedAt(LocalDateTime sourceUpdatedAt) { this.sourceUpdatedAt = sourceUpdatedAt; }
}
