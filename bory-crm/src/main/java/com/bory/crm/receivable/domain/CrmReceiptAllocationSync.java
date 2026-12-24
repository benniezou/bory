package com.bory.crm.receivable.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.common.domain.CrmMainEntity;

/**
 * ERP 到账与应收分配同步快照（只读投影，CRM 不提供任何写入入口）。
 */
@TableName("crm_receipt_allocation_sync")
public class CrmReceiptAllocationSync extends CrmMainEntity
{
    private static final long serialVersionUID = 1L;

    @TableField("source_system")
    private String sourceSystem;

    @TableField("source_company_id")
    private Long sourceCompanyId;

    @TableField("erp_document_id")
    private String erpDocumentId;

    @TableField("erp_receipt_id")
    private String erpReceiptId;

    @TableField(value = "erp_receipt_item_id", updateStrategy = FieldStrategy.ALWAYS)
    private String erpReceiptItemId;

    @TableField("erp_receivable_id")
    private String erpReceivableId;

    @TableField(value = "erp_receivable_item_id", updateStrategy = FieldStrategy.ALWAYS)
    private String erpReceivableItemId;

    @TableField(value = "receipt_sync_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long receiptSyncId;

    @TableField(value = "receivable_sync_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long receivableSyncId;

    @TableField("customer_id")
    private Long customerId;

    @TableField("currency_code")
    private String currencyCode;

    @TableField("allocated_amount")
    private BigDecimal allocatedAmount;

    @JsonFormat(pattern = "yyyy-MM-dd")
    @TableField(value = "allocation_date", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate allocationDate;

    @TableField(value = "erp_status", updateStrategy = FieldStrategy.ALWAYS)
    private String erpStatus;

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
    public String getErpReceiptId() { return erpReceiptId; }
    public void setErpReceiptId(String erpReceiptId) { this.erpReceiptId = erpReceiptId; }
    public String getErpReceiptItemId() { return erpReceiptItemId; }
    public void setErpReceiptItemId(String erpReceiptItemId) { this.erpReceiptItemId = erpReceiptItemId; }
    public String getErpReceivableId() { return erpReceivableId; }
    public void setErpReceivableId(String erpReceivableId) { this.erpReceivableId = erpReceivableId; }
    public String getErpReceivableItemId() { return erpReceivableItemId; }
    public void setErpReceivableItemId(String erpReceivableItemId) { this.erpReceivableItemId = erpReceivableItemId; }
    public Long getReceiptSyncId() { return receiptSyncId; }
    public void setReceiptSyncId(Long receiptSyncId) { this.receiptSyncId = receiptSyncId; }
    public Long getReceivableSyncId() { return receivableSyncId; }
    public void setReceivableSyncId(Long receivableSyncId) { this.receivableSyncId = receivableSyncId; }
    public Long getCustomerId() { return customerId; }
    public void setCustomerId(Long customerId) { this.customerId = customerId; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public BigDecimal getAllocatedAmount() { return allocatedAmount; }
    public void setAllocatedAmount(BigDecimal allocatedAmount) { this.allocatedAmount = allocatedAmount; }
    public LocalDate getAllocationDate() { return allocationDate; }
    public void setAllocationDate(LocalDate allocationDate) { this.allocationDate = allocationDate; }
    public String getErpStatus() { return erpStatus; }
    public void setErpStatus(String erpStatus) { this.erpStatus = erpStatus; }
    public String getSyncStatus() { return syncStatus; }
    public void setSyncStatus(String syncStatus) { this.syncStatus = syncStatus; }
    public LocalDateTime getLastSyncTime() { return lastSyncTime; }
    public void setLastSyncTime(LocalDateTime lastSyncTime) { this.lastSyncTime = lastSyncTime; }
    public LocalDateTime getSourceUpdatedAt() { return sourceUpdatedAt; }
    public void setSourceUpdatedAt(LocalDateTime sourceUpdatedAt) { this.sourceUpdatedAt = sourceUpdatedAt; }
}
