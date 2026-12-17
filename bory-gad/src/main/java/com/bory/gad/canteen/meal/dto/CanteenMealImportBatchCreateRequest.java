package com.bory.gad.canteen.meal.dto;

/** 就餐导入批次新增请求（批次号由编号规则生成，新建固定 UPLOADED）。 */
public class CanteenMealImportBatchCreateRequest {

    private Long companyId;

    private Long canteenId;

    private String sourceSystem;

    private Long fileRelationId;

    private String changeReason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getCanteenId() { return canteenId; }
    public void setCanteenId(Long canteenId) { this.canteenId = canteenId; }
    public String getSourceSystem() { return sourceSystem; }
    public void setSourceSystem(String sourceSystem) { this.sourceSystem = sourceSystem; }
    public Long getFileRelationId() { return fileRelationId; }
    public void setFileRelationId(Long fileRelationId) { this.fileRelationId = fileRelationId; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
}
