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
 * ERP 到账同步快照（只读投影，CRM 不提供任何写入入口）。
 */
@TableName("crm_receipt_sync")
public class CrmReceiptSync extends CrmMainEntity
{
    private static final long serialVersionUID = 1L;

    @TableField("source_system")
    private String sourceSystem;

    @TableField("source_company_id")
    private Long sourceCompanyId;

    @TableField("erp_document_id")
    private String erpDocumentId;

    @TableField("erp_document_code")
    private String erpDocumentCode;

    @TableField("customer_id")
    private Long customerId;

    @TableField(value = "contract_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long contractId;

    @TableField("currency_code")
    private String currencyCode;

    @JsonFormat(pattern = "yyyy-MM-dd")
    @TableField("receipt_date")
    private LocalDate receiptDate;

    @TableField("receipt_amount")
    private BigDecimal receiptAmount;

    @TableField("allocated_amount")
    private BigDecimal allocatedAmount;

    @TableField("unallocated_amount")
    private BigDecimal unallocatedAmount;

    @TableField(value = "erp_status", updateStrategy = FieldStrategy.ALWAYS)
    private String erpStatus;

    @TableField(value = "writeoff_status", updateStrategy = FieldStrategy.ALWAYS)
    private String writeoffStatus;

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
    public String getErpDocumentCode() { return erpDocumentCode; }
    public void setErpDocumentCode(String erpDocumentCode) { this.erpDocumentCode = erpDocumentCode; }
    public Long getCustomerId() { return customerId; }
    public void setCustomerId(Long customerId) { this.customerId = customerId; }
    public Long getContractId() { return contractId; }
    public void setContractId(Long contractId) { this.contractId = contractId; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public LocalDate getReceiptDate() { return receiptDate; }
    public void setReceiptDate(LocalDate receiptDate) { this.receiptDate = receiptDate; }
    public BigDecimal getReceiptAmount() { return receiptAmount; }
    public void setReceiptAmount(BigDecimal receiptAmount) { this.receiptAmount = receiptAmount; }
    public BigDecimal getAllocatedAmount() { return allocatedAmount; }
    public void setAllocatedAmount(BigDecimal allocatedAmount) { this.allocatedAmount = allocatedAmount; }
    public BigDecimal getUnallocatedAmount() { return unallocatedAmount; }
    public void setUnallocatedAmount(BigDecimal unallocatedAmount) { this.unallocatedAmount = unallocatedAmount; }
    public String getErpStatus() { return erpStatus; }
    public void setErpStatus(String erpStatus) { this.erpStatus = erpStatus; }
    public String getWriteoffStatus() { return writeoffStatus; }
    public void setWriteoffStatus(String writeoffStatus) { this.writeoffStatus = writeoffStatus; }
    public String getSyncStatus() { return syncStatus; }
    public void setSyncStatus(String syncStatus) { this.syncStatus = syncStatus; }
    public LocalDateTime getLastSyncTime() { return lastSyncTime; }
    public void setLastSyncTime(LocalDateTime lastSyncTime) { this.lastSyncTime = lastSyncTime; }
    public LocalDateTime getSourceUpdatedAt() { return sourceUpdatedAt; }
    public void setSourceUpdatedAt(LocalDateTime sourceUpdatedAt) { this.sourceUpdatedAt = sourceUpdatedAt; }
}
