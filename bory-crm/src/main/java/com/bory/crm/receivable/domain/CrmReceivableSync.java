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
 * ERP 应收同步快照（只读投影，CRM 不提供任何写入入口）。
 */
@TableName("crm_receivable_sync")
public class CrmReceivableSync extends CrmMainEntity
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

    @TableField(value = "receivable_plan_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long receivablePlanId;

    @TableField("currency_code")
    private String currencyCode;

    @TableField("receivable_amount")
    private BigDecimal receivableAmount;

    @TableField("written_off_amount")
    private BigDecimal writtenOffAmount;

    @TableField("outstanding_amount")
    private BigDecimal outstandingAmount;

    @JsonFormat(pattern = "yyyy-MM-dd")
    @TableField(value = "receivable_date", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate receivableDate;

    @JsonFormat(pattern = "yyyy-MM-dd")
    @TableField(value = "due_date", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate dueDate;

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
    public String getErpDocumentCode() { return erpDocumentCode; }
    public void setErpDocumentCode(String erpDocumentCode) { this.erpDocumentCode = erpDocumentCode; }
    public Long getCustomerId() { return customerId; }
    public void setCustomerId(Long customerId) { this.customerId = customerId; }
    public Long getContractId() { return contractId; }
    public void setContractId(Long contractId) { this.contractId = contractId; }
    public Long getReceivablePlanId() { return receivablePlanId; }
    public void setReceivablePlanId(Long receivablePlanId) { this.receivablePlanId = receivablePlanId; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public BigDecimal getReceivableAmount() { return receivableAmount; }
    public void setReceivableAmount(BigDecimal receivableAmount) { this.receivableAmount = receivableAmount; }
    public BigDecimal getWrittenOffAmount() { return writtenOffAmount; }
    public void setWrittenOffAmount(BigDecimal writtenOffAmount) { this.writtenOffAmount = writtenOffAmount; }
    public BigDecimal getOutstandingAmount() { return outstandingAmount; }
    public void setOutstandingAmount(BigDecimal outstandingAmount) { this.outstandingAmount = outstandingAmount; }
    public LocalDate getReceivableDate() { return receivableDate; }
    public void setReceivableDate(LocalDate receivableDate) { this.receivableDate = receivableDate; }
    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }
    public String getErpStatus() { return erpStatus; }
    public void setErpStatus(String erpStatus) { this.erpStatus = erpStatus; }
    public String getSyncStatus() { return syncStatus; }
    public void setSyncStatus(String syncStatus) { this.syncStatus = syncStatus; }
    public LocalDateTime getLastSyncTime() { return lastSyncTime; }
    public void setLastSyncTime(LocalDateTime lastSyncTime) { this.lastSyncTime = lastSyncTime; }
    public LocalDateTime getSourceUpdatedAt() { return sourceUpdatedAt; }
    public void setSourceUpdatedAt(LocalDateTime sourceUpdatedAt) { this.sourceUpdatedAt = sourceUpdatedAt; }
}
