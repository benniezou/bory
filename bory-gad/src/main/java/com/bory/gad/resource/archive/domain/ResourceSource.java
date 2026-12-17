package com.bory.gad.resource.archive.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * GAD办公资源来源记录（gad_resource_source）。
 */
@TableName("gad_resource_source")
public class ResourceSource implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("resource_id")
    private Long resourceId;

    @TableField("source_type")
    private String sourceType;

    @TableField("source_business_id")
    private Long sourceBusinessId;

    @TableField("source_line_id")
    private Long sourceLineId;

    @TableField("source_document_no")
    private String sourceDocumentNo;

    @TableField("supplier_id")
    private Long supplierId;

    @TableField("source_system")
    private String sourceSystem;

    @TableField("source_record_key")
    private String sourceRecordKey;

    @TableField("original_qty")
    private BigDecimal originalQty;

    @TableField("acquisition_price")
    private BigDecimal acquisitionPrice;

    @TableField("currency_code")
    private String currencyCode;

    @TableField("source_snapshot")
    private String sourceSnapshot;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getResourceId() { return resourceId; }
    public void setResourceId(Long resourceId) { this.resourceId = resourceId; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public Long getSourceBusinessId() { return sourceBusinessId; }
    public void setSourceBusinessId(Long sourceBusinessId) { this.sourceBusinessId = sourceBusinessId; }
    public Long getSourceLineId() { return sourceLineId; }
    public void setSourceLineId(Long sourceLineId) { this.sourceLineId = sourceLineId; }
    public String getSourceDocumentNo() { return sourceDocumentNo; }
    public void setSourceDocumentNo(String sourceDocumentNo) { this.sourceDocumentNo = sourceDocumentNo; }
    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
    public String getSourceSystem() { return sourceSystem; }
    public void setSourceSystem(String sourceSystem) { this.sourceSystem = sourceSystem; }
    public String getSourceRecordKey() { return sourceRecordKey; }
    public void setSourceRecordKey(String sourceRecordKey) { this.sourceRecordKey = sourceRecordKey; }
    public BigDecimal getOriginalQty() { return originalQty; }
    public void setOriginalQty(BigDecimal originalQty) { this.originalQty = originalQty; }
    public BigDecimal getAcquisitionPrice() { return acquisitionPrice; }
    public void setAcquisitionPrice(BigDecimal acquisitionPrice) { this.acquisitionPrice = acquisitionPrice; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getSourceSnapshot() { return sourceSnapshot; }
    public void setSourceSnapshot(String sourceSnapshot) { this.sourceSnapshot = sourceSnapshot; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
