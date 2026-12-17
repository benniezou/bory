package com.bory.gad.meeting.minutes.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * GAD 会议费用归集交接记录（gad_meeting_expense_sync_log）。
 *
 * <p>用于 GAD-04 到 GAD-10 的可靠数据交接（GAD-10 尚未落地，仅实现幂等协议）：
 * 同公司同 sync_key（固定 {@code GAD-MEETING-EXPENSE-{expenseId}}）唯一；
 * 状态机：PENDING → SUCCESS/FAILED，PENDING/FAILED 可复用重试回 PENDING，SUCCESS → REVERSED。
 */
@TableName("gad_meeting_expense_sync_log")
public class MeetingExpenseSyncLog implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("expense_id")
    private Long expenseId;

    @TableField("sync_key")
    private String syncKey;

    @TableField("target_module")
    private String targetModule;

    @TableField("target_record_id")
    private Long targetRecordId;

    /** 发送数据快照 JSON（费用主档 + 明细行） */
    @TableField("payload_snapshot")
    private String payloadSnapshot;

    /** PENDING/SUCCESS/FAILED/REVERSED */
    @TableField("sync_status")
    private String syncStatus;

    @TableField("attempt_count")
    private Integer attemptCount;

    @TableField("last_attempt_at")
    private LocalDateTime lastAttemptAt;

    @TableField("result_message")
    private String resultMessage;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getExpenseId() { return expenseId; }
    public void setExpenseId(Long expenseId) { this.expenseId = expenseId; }
    public String getSyncKey() { return syncKey; }
    public void setSyncKey(String syncKey) { this.syncKey = syncKey; }
    public String getTargetModule() { return targetModule; }
    public void setTargetModule(String targetModule) { this.targetModule = targetModule; }
    public Long getTargetRecordId() { return targetRecordId; }
    public void setTargetRecordId(Long targetRecordId) { this.targetRecordId = targetRecordId; }
    public String getPayloadSnapshot() { return payloadSnapshot; }
    public void setPayloadSnapshot(String payloadSnapshot) { this.payloadSnapshot = payloadSnapshot; }
    public String getSyncStatus() { return syncStatus; }
    public void setSyncStatus(String syncStatus) { this.syncStatus = syncStatus; }
    public Integer getAttemptCount() { return attemptCount; }
    public void setAttemptCount(Integer attemptCount) { this.attemptCount = attemptCount; }
    public LocalDateTime getLastAttemptAt() { return lastAttemptAt; }
    public void setLastAttemptAt(LocalDateTime lastAttemptAt) { this.lastAttemptAt = lastAttemptAt; }
    public String getResultMessage() { return resultMessage; }
    public void setResultMessage(String resultMessage) { this.resultMessage = resultMessage; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
