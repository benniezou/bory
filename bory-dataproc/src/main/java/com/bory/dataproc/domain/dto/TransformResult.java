package com.bory.dataproc.domain.dto;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.util.List;
import java.util.Map;

/**
 * 转换结果DTO
 *
 * @author bory
 */
public class TransformResult
{
    /** 是否成功 */
    private Boolean success;

    /** 成功数量 */
    private Integer successCount;

    /** 失败数量 */
    private Integer failCount;

    /** 错误信息列表 */
    private List<String> errors;

    /** 提醒列表：不算失败、但会让某些列静默保持空值/现值(试跑返回，前端单独样式展示) */
    private List<String> warnings;

    /** 预览数据(转换后的样本数据) */
    private List<Map<String, Object>> previewData;

    /** 消息 */
    private String message;

    /** 试跑执行计划(dry-run 时返回，含 insert/update 计数、未知列、样例行、示例SQL) */
    private Map<String, Object> plan;

    /** 本次批次日志ID(=dat_run_log.id)，前端可据此轮询进度或取消；雪花ID 需按字符串下发，避免 JS 精度丢失 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long runId;

    /** 本批从源端实际读取行数 */
    private Integer rowsRead;

    /** 提交批次数 */
    private Integer batchCount;

    /** 本次起始/推进到的水位 */
    private String wmFrom;
    private String wmTo;

    public Boolean getSuccess() { return success; }
    public void setSuccess(Boolean success) { this.success = success; }
    public Integer getSuccessCount() { return successCount; }
    public void setSuccessCount(Integer successCount) { this.successCount = successCount; }
    public Integer getFailCount() { return failCount; }
    public void setFailCount(Integer failCount) { this.failCount = failCount; }
    public List<String> getErrors() { return errors; }
    public void setErrors(List<String> errors) { this.errors = errors; }
    public List<String> getWarnings() { return warnings; }
    public void setWarnings(List<String> warnings) { this.warnings = warnings; }
    public List<Map<String, Object>> getPreviewData() { return previewData; }
    public void setPreviewData(List<Map<String, Object>> previewData) { this.previewData = previewData; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public Map<String, Object> getPlan() { return plan; }
    public void setPlan(Map<String, Object> plan) { this.plan = plan; }
    public Long getRunId() { return runId; }
    public void setRunId(Long runId) { this.runId = runId; }
    public Integer getRowsRead() { return rowsRead; }
    public void setRowsRead(Integer rowsRead) { this.rowsRead = rowsRead; }
    public Integer getBatchCount() { return batchCount; }
    public void setBatchCount(Integer batchCount) { this.batchCount = batchCount; }
    public String getWmFrom() { return wmFrom; }
    public void setWmFrom(String wmFrom) { this.wmFrom = wmFrom; }
    public String getWmTo() { return wmTo; }
    public void setWmTo(String wmTo) { this.wmTo = wmTo; }
}
