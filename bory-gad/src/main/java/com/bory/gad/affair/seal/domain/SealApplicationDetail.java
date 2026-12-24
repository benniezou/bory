package com.bory.gad.affair.seal.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** 用印申请文件明细（一申请多文件，独立币种与合同期限）。 */
@TableName("gad_seal_application_detail")
public class SealApplicationDetail implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("application_id")
    private Long applicationId;

    @TableField("counterparty_name")
    private String counterpartyName;

    @TableField("document_type")
    private String documentType;

    @TableField("document_amount")
    private BigDecimal documentAmount;

    @TableField("currency_code")
    private String currencyCode;

    @TableField("start_date")
    private LocalDate startDate;

    @TableField("contract_term")
    private Integer contractTerm;

    @TableField("contract_term_unit")
    private String contractTermUnit;

    @TableField("expiry_date")
    private LocalDate expiryDate;

    @TableField("expiry_manual_flag")
    private Integer expiryManualFlag;

    @TableField("document_file_relation_id")
    private Long documentFileRelationId;

    @TableField("remark")
    private String remark;

    @TableField("sort_order")
    private Integer sortOrder;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    @TableField(exist = false)
    private String expiryOverrideReason;

    /** 到期日变更日志的旧值（仅服务层与事务层内部传递，不落库）。 */
    @TableField(exist = false)
    private String expiryChangeFrom;

    @TableField(exist = false)
    private Long documentFileId;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getApplicationId() { return applicationId; }
    public void setApplicationId(Long applicationId) { this.applicationId = applicationId; }
    public String getCounterpartyName() { return counterpartyName; }
    public void setCounterpartyName(String counterpartyName) { this.counterpartyName = counterpartyName; }
    public String getDocumentType() { return documentType; }
    public void setDocumentType(String documentType) { this.documentType = documentType; }
    public BigDecimal getDocumentAmount() { return documentAmount; }
    public void setDocumentAmount(BigDecimal documentAmount) { this.documentAmount = documentAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }
    public Integer getContractTerm() { return contractTerm; }
    public void setContractTerm(Integer contractTerm) { this.contractTerm = contractTerm; }
    public String getContractTermUnit() { return contractTermUnit; }
    public void setContractTermUnit(String contractTermUnit) { this.contractTermUnit = contractTermUnit; }
    public LocalDate getExpiryDate() { return expiryDate; }
    public void setExpiryDate(LocalDate expiryDate) { this.expiryDate = expiryDate; }
    public Integer getExpiryManualFlag() { return expiryManualFlag; }
    public void setExpiryManualFlag(Integer expiryManualFlag) { this.expiryManualFlag = expiryManualFlag; }
    public Long getDocumentFileRelationId() { return documentFileRelationId; }
    public void setDocumentFileRelationId(Long documentFileRelationId) { this.documentFileRelationId = documentFileRelationId; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public String getExpiryOverrideReason() { return expiryOverrideReason; }
    public void setExpiryOverrideReason(String expiryOverrideReason) { this.expiryOverrideReason = expiryOverrideReason; }
    public String getExpiryChangeFrom() { return expiryChangeFrom; }
    public void setExpiryChangeFrom(String expiryChangeFrom) { this.expiryChangeFrom = expiryChangeFrom; }
    public Long getDocumentFileId() { return documentFileId; }
    public void setDocumentFileId(Long documentFileId) { this.documentFileId = documentFileId; }
}
