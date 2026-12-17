package com.bory.gad.canteen.meal.dto;

/** 就餐导入明细新增/修改请求（仅 UPLOADED 批次与 PENDING 明细可维护；幂等键全局唯一）。 */
public class CanteenMealImportLineUpsertRequest {

    private Long id;

    private Long companyId;

    private Long batchId;

    private Integer lineNo;

    private String sourceRecordNo;

    private String sourceSnapshot;

    private String idempotencyKey;

    private String changeReason;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getBatchId() { return batchId; }
    public void setBatchId(Long batchId) { this.batchId = batchId; }
    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }
    public String getSourceRecordNo() { return sourceRecordNo; }
    public void setSourceRecordNo(String sourceRecordNo) { this.sourceRecordNo = sourceRecordNo; }
    public String getSourceSnapshot() { return sourceSnapshot; }
    public void setSourceSnapshot(String sourceSnapshot) { this.sourceSnapshot = sourceSnapshot; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
}
