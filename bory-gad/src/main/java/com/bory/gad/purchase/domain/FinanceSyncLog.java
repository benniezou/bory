package com.bory.gad.purchase.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 财务数据同步日志（表 gad_finance_sync_log，GAD-02.1.8 D04/G7）。
 *
 * <p>只追加：一次同步一条，改状态、重放都新增行，不 UPDATE 历史行——事后要能回答
 * 「哪天、谁、拿了什么口径」。表本身没有 del_flag / version_no，不要加。
 */
@TableName("gad_finance_sync_log")
public class FinanceSyncLog implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("sync_batch_no")
    private String syncBatchNo;

    @TableField("target_system")
    private String targetSystem;

    /** INVOICE / PAYMENT / PAYABLE / LEDGER */
    @TableField("sync_type")
    private String syncType;

    @TableField("period_key")
    private String periodKey;

    /** 请求摘要（SHA-256 指纹 + 关键参数），不含凭据。 */
    @TableField("request_payload")
    private String requestPayload;

    @TableField("row_count")
    private Integer rowCount;

    /** SUCCESS / PARTIAL / FAILED / MISSING */
    @TableField("status")
    private String status;

    @TableField("error_message")
    private String errorMessage;

    /** 缺失字段清单：付款数据缺失要显示缺失，不得记 0。 */
    @TableField("missing_fields")
    private String missingFields;

    @TableField("data_as_of")
    private LocalDateTime dataAsOf;

    @TableField("synced_by")
    private Long syncedBy;

    @TableField("synced_at")
    private LocalDateTime syncedAt;

    @TableField("remark")
    private String remark;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getSyncBatchNo() { return syncBatchNo; }
    public void setSyncBatchNo(String syncBatchNo) { this.syncBatchNo = syncBatchNo; }
    public String getTargetSystem() { return targetSystem; }
    public void setTargetSystem(String targetSystem) { this.targetSystem = targetSystem; }
    public String getSyncType() { return syncType; }
    public void setSyncType(String syncType) { this.syncType = syncType; }
    public String getPeriodKey() { return periodKey; }
    public void setPeriodKey(String periodKey) { this.periodKey = periodKey; }
    public String getRequestPayload() { return requestPayload; }
    public void setRequestPayload(String requestPayload) { this.requestPayload = requestPayload; }
    public Integer getRowCount() { return rowCount; }
    public void setRowCount(Integer rowCount) { this.rowCount = rowCount; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public String getMissingFields() { return missingFields; }
    public void setMissingFields(String missingFields) { this.missingFields = missingFields; }
    public LocalDateTime getDataAsOf() { return dataAsOf; }
    public void setDataAsOf(LocalDateTime dataAsOf) { this.dataAsOf = dataAsOf; }
    public Long getSyncedBy() { return syncedBy; }
    public void setSyncedBy(Long syncedBy) { this.syncedBy = syncedBy; }
    public LocalDateTime getSyncedAt() { return syncedAt; }
    public void setSyncedAt(LocalDateTime syncedAt) { this.syncedAt = syncedAt; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
