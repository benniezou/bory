package com.bory.gad.affair.seal.dto;

import java.time.LocalDateTime;

/** 实际用印登记请求。 */
public class SealApplicationUseRequest {

    private Integer actualDocumentCount;

    private Integer actualSealCount;

    private LocalDateTime usedAt;

    /** COMPLETED/VOID/ABNORMAL，默认 COMPLETED */
    private String usageResult;

    private String usageRemark;

    private Long usageLocationId;

    private Long witnessedBy;

    private Long documentFileRelationId;

    public Integer getActualDocumentCount() { return actualDocumentCount; }
    public void setActualDocumentCount(Integer actualDocumentCount) { this.actualDocumentCount = actualDocumentCount; }
    public Integer getActualSealCount() { return actualSealCount; }
    public void setActualSealCount(Integer actualSealCount) { this.actualSealCount = actualSealCount; }
    public LocalDateTime getUsedAt() { return usedAt; }
    public void setUsedAt(LocalDateTime usedAt) { this.usedAt = usedAt; }
    public String getUsageResult() { return usageResult; }
    public void setUsageResult(String usageResult) { this.usageResult = usageResult; }
    public String getUsageRemark() { return usageRemark; }
    public void setUsageRemark(String usageRemark) { this.usageRemark = usageRemark; }
    public Long getUsageLocationId() { return usageLocationId; }
    public void setUsageLocationId(Long usageLocationId) { this.usageLocationId = usageLocationId; }
    public Long getWitnessedBy() { return witnessedBy; }
    public void setWitnessedBy(Long witnessedBy) { this.witnessedBy = witnessedBy; }
    public Long getDocumentFileRelationId() { return documentFileRelationId; }
    public void setDocumentFileRelationId(Long documentFileRelationId) { this.documentFileRelationId = documentFileRelationId; }
}
