package com.bory.gad.purchase.vo;

import java.util.List;

/**
 * 财务同步日志出参（表 gad_finance_sync_log，只追加）。
 *
 * <p>失败不改业务状态：状态只有 SUCCESS / PARTIAL / FAILED / MISSING，
 * 缺字段进 missingFields，业务侧对应金额列仍为 null。
 */
public class FinanceSyncLogVO {

    private String id;

    private String companyId;

    private String syncBatchNo;

    private String targetSystem;

    /** INVOICE / PAYMENT / PAYABLE / LEDGER。 */
    private String syncType;

    private String periodKey;

    private Integer rowCount;

    private String status;

    private String errorMessage;

    /** 缺失字段列表（服务端把逗号串拆开）。 */
    private List<String> missingFields;

    private String dataAsOf;

    private String syncedBy;

    private String syncedByName;

    private String syncedAt;

    private String remark;

    /** 本请求是否为幂等重放命中的原结果。 */
    private Boolean replayed;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getSyncBatchNo() { return syncBatchNo; }
    public void setSyncBatchNo(String syncBatchNo) { this.syncBatchNo = syncBatchNo; }
    public String getTargetSystem() { return targetSystem; }
    public void setTargetSystem(String targetSystem) { this.targetSystem = targetSystem; }
    public String getSyncType() { return syncType; }
    public void setSyncType(String syncType) { this.syncType = syncType; }
    public String getPeriodKey() { return periodKey; }
    public void setPeriodKey(String periodKey) { this.periodKey = periodKey; }
    public Integer getRowCount() { return rowCount; }
    public void setRowCount(Integer rowCount) { this.rowCount = rowCount; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public List<String> getMissingFields() { return missingFields; }
    public void setMissingFields(List<String> missingFields) { this.missingFields = missingFields; }
    public String getDataAsOf() { return dataAsOf; }
    public void setDataAsOf(String dataAsOf) { this.dataAsOf = dataAsOf; }
    public String getSyncedBy() { return syncedBy; }
    public void setSyncedBy(String syncedBy) { this.syncedBy = syncedBy; }
    public String getSyncedByName() { return syncedByName; }
    public void setSyncedByName(String syncedByName) { this.syncedByName = syncedByName; }
    public String getSyncedAt() { return syncedAt; }
    public void setSyncedAt(String syncedAt) { this.syncedAt = syncedAt; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Boolean getReplayed() { return replayed; }
    public void setReplayed(Boolean replayed) { this.replayed = replayed; }
}
