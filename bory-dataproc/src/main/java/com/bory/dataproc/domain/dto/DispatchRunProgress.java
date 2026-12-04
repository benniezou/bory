package com.bory.dataproc.domain.dto;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * 一次数据同步的实时进度快照（内存态，供前端进度条轮询）。
 *
 * <p>生命周期：提交异步执行时创建 → 执行线程按批更新 → 结束后保留 15 分钟供回看，
 * 之后由注册表清理；权威结果始终以 dat_run_log 为准（进程重启后仍可查日志）。</p>
 *
 * @author benny
 */
public class DispatchRunProgress
{
    /** 运行ID(= dat_run_log 主键，日志与进度共用一个标识)；雪花ID 需按字符串下发，避免 JS 精度丢失 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long runId;

    /** 调度ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long mappingId;

    /** 调度名称 */
    private String mappingName;

    /** 目标表 */
    private String targetTable;

    /** 状态: 0成功 1失败 2运行中 3已取消 */
    private String status;

    /** 阶段: PREPARING/READING/WRITING/DONE/CANCELED/FAILED */
    private String phase;

    /** 同步模式: FULL/INCR */
    private String syncMode;

    /** 本次起始水位 */
    private String wmFrom;

    /** 本次推进到的水位 */
    private String wmTo;

    /** 已读取行数 */
    private int rowsRead;

    /** 已写入成功行数 */
    private int successCount;

    /** 失败行数 */
    private int failCount;

    /** 已提交批次数 */
    private int batchCount;

    /** 源端总行数(试算，未知为 0) */
    private long totalRows;

    /** 开始时间 */
    private Date startTime;

    /** 结束时间(运行中为 null) */
    private Date endTime;

    /** 结果消息 */
    private String message;

    /** 错误明细(最多 20 条) */
    private List<String> errors = new ArrayList<>();

    /** 取消请求标记(执行线程每批检查一次) */
    private volatile boolean cancelRequested;

    /** 内存态过期时间(结束后保留一段时间供回看) */
    private volatile long expireAt;

    public Long getRunId() { return runId; }
    public void setRunId(Long runId) { this.runId = runId; }
    public Long getMappingId() { return mappingId; }
    public void setMappingId(Long mappingId) { this.mappingId = mappingId; }
    public String getMappingName() { return mappingName; }
    public void setMappingName(String mappingName) { this.mappingName = mappingName; }
    public String getTargetTable() { return targetTable; }
    public void setTargetTable(String targetTable) { this.targetTable = targetTable; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getPhase() { return phase; }
    public void setPhase(String phase) { this.phase = phase; }
    public String getSyncMode() { return syncMode; }
    public void setSyncMode(String syncMode) { this.syncMode = syncMode; }
    public String getWmFrom() { return wmFrom; }
    public void setWmFrom(String wmFrom) { this.wmFrom = wmFrom; }
    public String getWmTo() { return wmTo; }
    public void setWmTo(String wmTo) { this.wmTo = wmTo; }
    public int getRowsRead() { return rowsRead; }
    public void setRowsRead(int rowsRead) { this.rowsRead = rowsRead; }
    public int getSuccessCount() { return successCount; }
    public void setSuccessCount(int successCount) { this.successCount = successCount; }
    public int getFailCount() { return failCount; }
    public void setFailCount(int failCount) { this.failCount = failCount; }
    public int getBatchCount() { return batchCount; }
    public void setBatchCount(int batchCount) { this.batchCount = batchCount; }
    public long getTotalRows() { return totalRows; }
    public void setTotalRows(long totalRows) { this.totalRows = totalRows; }
    public Date getStartTime() { return startTime; }
    public void setStartTime(Date startTime) { this.startTime = startTime; }
    public Date getEndTime() { return endTime; }
    public void setEndTime(Date endTime) { this.endTime = endTime; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public List<String> getErrors() { return errors; }
    public void setErrors(List<String> errors) { this.errors = errors; }
    public boolean isCancelRequested() { return cancelRequested; }
    public void requestCancel() { this.cancelRequested = true; }
    public long getExpireAt() { return expireAt; }
    public void setExpireAt(long expireAt) { this.expireAt = expireAt; }

    /** 已运行毫秒数(运行中实时计算) */
    public Long getElapsedMs()
    {
        long end = endTime != null ? endTime.getTime() : System.currentTimeMillis();
        return startTime != null ? end - startTime.getTime() : null;
    }

    /** 速率(行/秒)，前端据此显示"预计还需" */
    public Integer getRatePerSec()
    {
        Long ms = getElapsedMs();
        if (ms == null || ms <= 0 || rowsRead <= 0) return null;
        return (int) Math.round(rowsRead * 1000.0 / ms);
    }

    /** 进度百分比：有总数按行数算，否则按批次粗算(不定进度) */
    public Integer getPercent()
    {
        if (totalRows > 0)
        {
            return (int) Math.min(99, Math.round(rowsRead * 100.0 / totalRows));
        }
        return "2".equals(status) ? null : 100;
    }
}
