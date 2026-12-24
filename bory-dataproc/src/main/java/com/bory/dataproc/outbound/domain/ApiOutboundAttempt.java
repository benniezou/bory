package com.bory.dataproc.outbound.domain;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.util.Date;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 外呼尝试历史 api_outbound_attempt（只追加不改）：重试轨迹、签名对账、SLI 的唯一数据源。
 *
 * <p>不继承 BaseEntity —— 追加表没有 update_by/update_time/remark 语义，硬凑审计列反而要多三个空列。
 *
 * @author bory
 */
@TableName("api_outbound_attempt")
public class ApiOutboundAttempt implements Serializable
{
    /** 雪花主键 */
    @TableId(value = "attempt_id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long attemptId;

    /** 所属任务 */
    private Long taskId;

    /** 第几次尝试 */
    private Integer attemptNo;

    /** 开始时刻（DB 时钟） */
    private Date startedTime;

    /** 结束时刻（DB 时钟） */
    private Date finishedTime;

    /** 对端状态码；未拿到响应时为空 */
    private Integer statusCode;

    /** 结局枚举名 */
    private String outcome;

    /** 机器可读错误码 */
    private String errorCode;

    /** 本次耗时 */
    private Integer durationMs;

    /** 本次响应字节数 */
    private Integer responseBytes;

    /** 是否截断：0 否 1 是 */
    private Integer truncated = 0;

    /** Retry-After 解析结果 */
    private Integer retryAfterMs;

    /** 本次实际发送字节的哈希 */
    private String requestSha256;

    /** 执行者标识 */
    private String workerId;

    /** 创建时间 */
    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private Date gmtCreate;

    public Long getAttemptId()
    {
        return attemptId;
    }

    public void setAttemptId(Long attemptId)
    {
        this.attemptId = attemptId;
    }

    public Long getTaskId()
    {
        return taskId;
    }

    public void setTaskId(Long taskId)
    {
        this.taskId = taskId;
    }

    public Integer getAttemptNo()
    {
        return attemptNo;
    }

    public void setAttemptNo(Integer attemptNo)
    {
        this.attemptNo = attemptNo;
    }

    public Date getStartedTime()
    {
        return startedTime;
    }

    public void setStartedTime(Date startedTime)
    {
        this.startedTime = startedTime;
    }

    public Date getFinishedTime()
    {
        return finishedTime;
    }

    public void setFinishedTime(Date finishedTime)
    {
        this.finishedTime = finishedTime;
    }

    public Integer getStatusCode()
    {
        return statusCode;
    }

    public void setStatusCode(Integer statusCode)
    {
        this.statusCode = statusCode;
    }

    public String getOutcome()
    {
        return outcome;
    }

    public void setOutcome(String outcome)
    {
        this.outcome = outcome;
    }

    public String getErrorCode()
    {
        return errorCode;
    }

    public void setErrorCode(String errorCode)
    {
        this.errorCode = errorCode;
    }

    public Integer getDurationMs()
    {
        return durationMs;
    }

    public void setDurationMs(Integer durationMs)
    {
        this.durationMs = durationMs;
    }

    public Integer getResponseBytes()
    {
        return responseBytes;
    }

    public void setResponseBytes(Integer responseBytes)
    {
        this.responseBytes = responseBytes;
    }

    public Integer getTruncated()
    {
        return truncated;
    }

    public void setTruncated(Integer truncated)
    {
        this.truncated = truncated;
    }

    public Integer getRetryAfterMs()
    {
        return retryAfterMs;
    }

    public void setRetryAfterMs(Integer retryAfterMs)
    {
        this.retryAfterMs = retryAfterMs;
    }

    public String getRequestSha256()
    {
        return requestSha256;
    }

    public void setRequestSha256(String requestSha256)
    {
        this.requestSha256 = requestSha256;
    }

    public String getWorkerId()
    {
        return workerId;
    }

    public void setWorkerId(String workerId)
    {
        this.workerId = workerId;
    }

    public Date getGmtCreate()
    {
        return gmtCreate;
    }

    public void setGmtCreate(Date gmtCreate)
    {
        this.gmtCreate = gmtCreate;
    }

private static final long serialVersionUID = 1L;
}
