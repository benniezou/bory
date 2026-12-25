package com.bory.eam.inspection.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import java.io.Serializable;
import java.time.LocalDateTime;

/** 统一巡检引擎表 insp_api_log 实体（由权威 DDL 生成，字段与列一一对应）。 */
@TableName("insp_api_log")
public class InspApiLog implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id; // 雪花主键
    @TableField("task_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long taskId; // 任务ID，insp_task.id
    @TableField("task_item_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long taskItemId; // 任务项目ID，insp_task_item.id
    @TableField("api_config_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long apiConfigId; // API配置ID，insp_api_config.id
    @TableField("api_mapping_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long apiMappingId; // API映射ID，insp_api_mapping.id
    @TableField("request_summary")
    private String requestSummary; // 脱敏后的请求摘要
    @TableField("response_summary")
    private String responseSummary; // 脱敏后的响应摘要
    @TableField("response_value")
    private String responseValue; // 脱敏后的提取值
    @TableField("request_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime requestAt; // 请求时间
    @TableField("response_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime responseAt; // 响应时间
    @TableField("duration_ms")
    private Integer durationMs; // 耗时毫秒
    @TableField("http_status")
    private Integer httpStatus; // HTTP状态码
    @TableField("call_status")
    private String callStatus; // 调用状态：SUCCESS/FAILED/TIMEOUT
    @TableField("error_message")
    private String errorMessage; // 脱敏后的错误信息
    @TableField("retry_no")
    private Integer retryNo; // 重试序号
    @TableField("create_by")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long createBy; // 创建人ID
    @TableField("create_time")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime; // 创建时间
    @TableField("update_by")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long updateBy; // 更新人ID
    @TableField("update_time")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime; // 更新时间

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getTaskId() {
        return taskId;
    }

    public void setTaskId(Long taskId) {
        this.taskId = taskId;
    }

    public Long getTaskItemId() {
        return taskItemId;
    }

    public void setTaskItemId(Long taskItemId) {
        this.taskItemId = taskItemId;
    }

    public Long getApiConfigId() {
        return apiConfigId;
    }

    public void setApiConfigId(Long apiConfigId) {
        this.apiConfigId = apiConfigId;
    }

    public Long getApiMappingId() {
        return apiMappingId;
    }

    public void setApiMappingId(Long apiMappingId) {
        this.apiMappingId = apiMappingId;
    }

    public String getRequestSummary() {
        return requestSummary;
    }

    public void setRequestSummary(String requestSummary) {
        this.requestSummary = requestSummary;
    }

    public String getResponseSummary() {
        return responseSummary;
    }

    public void setResponseSummary(String responseSummary) {
        this.responseSummary = responseSummary;
    }

    public String getResponseValue() {
        return responseValue;
    }

    public void setResponseValue(String responseValue) {
        this.responseValue = responseValue;
    }

    public LocalDateTime getRequestAt() {
        return requestAt;
    }

    public void setRequestAt(LocalDateTime requestAt) {
        this.requestAt = requestAt;
    }

    public LocalDateTime getResponseAt() {
        return responseAt;
    }

    public void setResponseAt(LocalDateTime responseAt) {
        this.responseAt = responseAt;
    }

    public Integer getDurationMs() {
        return durationMs;
    }

    public void setDurationMs(Integer durationMs) {
        this.durationMs = durationMs;
    }

    public Integer getHttpStatus() {
        return httpStatus;
    }

    public void setHttpStatus(Integer httpStatus) {
        this.httpStatus = httpStatus;
    }

    public String getCallStatus() {
        return callStatus;
    }

    public void setCallStatus(String callStatus) {
        this.callStatus = callStatus;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    public Integer getRetryNo() {
        return retryNo;
    }

    public void setRetryNo(Integer retryNo) {
        this.retryNo = retryNo;
    }

    public Long getCreateBy() {
        return createBy;
    }

    public void setCreateBy(Long createBy) {
        this.createBy = createBy;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }

    public Long getUpdateBy() {
        return updateBy;
    }

    public void setUpdateBy(Long updateBy) {
        this.updateBy = updateBy;
    }

    public LocalDateTime getUpdateTime() {
        return updateTime;
    }

    public void setUpdateTime(LocalDateTime updateTime) {
        this.updateTime = updateTime;
    }
}
