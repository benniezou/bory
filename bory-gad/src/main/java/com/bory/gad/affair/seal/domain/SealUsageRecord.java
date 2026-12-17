package com.bory.gad.affair.seal.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 实际用印记录（表 gad_seal_usage_record，只追加）。
 *
 * <p>与用印申请审核动作分离：仅 APPROVED 的申请可由非申请人、非审核人登记实际用印。
 */
@TableName("gad_seal_usage_record")
public class SealUsageRecord implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("usage_no")
    private String usageNo;

    @TableField("application_id")
    private Long applicationId;

    @TableField("seal_id")
    private Long sealId;

    @TableField("document_title")
    private String documentTitle;

    @TableField("actual_document_count")
    private Integer actualDocumentCount;

    @TableField("actual_seal_count")
    private Integer actualSealCount;

    @TableField("used_by")
    private Long usedBy;

    @TableField("witnessed_by")
    private Long witnessedBy;

    @TableField("used_at")
    private LocalDateTime usedAt;

    @TableField("usage_location_id")
    private Long usageLocationId;

    @TableField("document_file_relation_id")
    private Long documentFileRelationId;

    @TableField("usage_result")
    private String usageResult;

    @TableField("usage_remark")
    private String usageRemark;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getUsageNo() { return usageNo; }
    public void setUsageNo(String usageNo) { this.usageNo = usageNo; }
    public Long getApplicationId() { return applicationId; }
    public void setApplicationId(Long applicationId) { this.applicationId = applicationId; }
    public Long getSealId() { return sealId; }
    public void setSealId(Long sealId) { this.sealId = sealId; }
    public String getDocumentTitle() { return documentTitle; }
    public void setDocumentTitle(String documentTitle) { this.documentTitle = documentTitle; }
    public Integer getActualDocumentCount() { return actualDocumentCount; }
    public void setActualDocumentCount(Integer actualDocumentCount) { this.actualDocumentCount = actualDocumentCount; }
    public Integer getActualSealCount() { return actualSealCount; }
    public void setActualSealCount(Integer actualSealCount) { this.actualSealCount = actualSealCount; }
    public Long getUsedBy() { return usedBy; }
    public void setUsedBy(Long usedBy) { this.usedBy = usedBy; }
    public Long getWitnessedBy() { return witnessedBy; }
    public void setWitnessedBy(Long witnessedBy) { this.witnessedBy = witnessedBy; }
    public LocalDateTime getUsedAt() { return usedAt; }
    public void setUsedAt(LocalDateTime usedAt) { this.usedAt = usedAt; }
    public Long getUsageLocationId() { return usageLocationId; }
    public void setUsageLocationId(Long usageLocationId) { this.usageLocationId = usageLocationId; }
    public Long getDocumentFileRelationId() { return documentFileRelationId; }
    public void setDocumentFileRelationId(Long documentFileRelationId) { this.documentFileRelationId = documentFileRelationId; }
    public String getUsageResult() { return usageResult; }
    public void setUsageResult(String usageResult) { this.usageResult = usageResult; }
    public String getUsageRemark() { return usageRemark; }
    public void setUsageRemark(String usageRemark) { this.usageRemark = usageRemark; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
