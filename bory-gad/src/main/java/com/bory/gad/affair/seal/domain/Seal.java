package com.bory.gad.affair.seal.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 印章档案（表 gad_seal，GAD-09 批次2B）。
 *
 * <p>seal_status：DRAFT → ACTIVE ⇄ SUSPENDED；ACTIVE → LOST；ACTIVE/SUSPENDED/LOST → CLOSED/DESTROYED。
 * 同公司下 seal_code 唯一。
 */
@TableName("gad_seal")
public class Seal implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("seal_code")
    private String sealCode;

    @TableField("seal_name")
    private String sealName;

    @TableField("seal_type")
    private String sealType;

    @TableField("seal_number")
    private String sealNumber;

    @TableField("applicable_scope")
    private String applicableScope;

    @TableField("custodian_employee_id")
    private Long custodianEmployeeId;

    @TableField("custodian_name")
    private String custodianName;

    @TableField("storage_location_id")
    private Long storageLocationId;

    @TableField("enabled_date")
    private LocalDate enabledDate;

    @TableField("disabled_date")
    private LocalDate disabledDate;

    @TableField("seal_status")
    private String sealStatus;

    @TableField("image_file_relation_id")
    private Long imageFileRelationId;

    @TableField("remark")
    private String remark;

    @TableField("created_by")
    private Long createdBy;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getSealCode() { return sealCode; }
    public void setSealCode(String sealCode) { this.sealCode = sealCode; }
    public String getSealName() { return sealName; }
    public void setSealName(String sealName) { this.sealName = sealName; }
    public String getSealType() { return sealType; }
    public void setSealType(String sealType) { this.sealType = sealType; }
    public String getSealNumber() { return sealNumber; }
    public void setSealNumber(String sealNumber) { this.sealNumber = sealNumber; }
    public String getApplicableScope() { return applicableScope; }
    public void setApplicableScope(String applicableScope) { this.applicableScope = applicableScope; }
    public Long getCustodianEmployeeId() { return custodianEmployeeId; }
    public void setCustodianEmployeeId(Long custodianEmployeeId) { this.custodianEmployeeId = custodianEmployeeId; }
    public String getCustodianName() { return custodianName; }
    public void setCustodianName(String custodianName) { this.custodianName = custodianName; }
    public Long getStorageLocationId() { return storageLocationId; }
    public void setStorageLocationId(Long storageLocationId) { this.storageLocationId = storageLocationId; }
    public LocalDate getEnabledDate() { return enabledDate; }
    public void setEnabledDate(LocalDate enabledDate) { this.enabledDate = enabledDate; }
    public LocalDate getDisabledDate() { return disabledDate; }
    public void setDisabledDate(LocalDate disabledDate) { this.disabledDate = disabledDate; }
    public String getSealStatus() { return sealStatus; }
    public void setSealStatus(String sealStatus) { this.sealStatus = sealStatus; }
    public Long getImageFileRelationId() { return imageFileRelationId; }
    public void setImageFileRelationId(Long imageFileRelationId) { this.imageFileRelationId = imageFileRelationId; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
