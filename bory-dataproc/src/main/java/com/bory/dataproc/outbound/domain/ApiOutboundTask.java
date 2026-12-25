package com.bory.dataproc.outbound.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.annotation.Excel;
import com.bory.common.core.domain.BaseEntity;
import java.util.Date;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 动态外呼任务主表 api_outbound_task。
 * <p>不要 execution_id：参考实现用 UUIDv7 当对外标识，本仓主键口径是雪花 Long，
 * 两套 ID 并存只会让排障时查错表，对外一律用 taskId（字符串）。
 * <p>update_time 只由数据库 NOW() 或 MP 自动填充维护，DDL 不写 ON UPDATE CURRENT_TIMESTAMP，
 * 否则高频状态流转下两条时钟来源对不上。
 * <p>{@code @Excel} 只标台账列：request_body / request_headers / credential_key / 租约与锁态刻意不标
 * （ExcelUtil 只导出带注解的字段）。导出的文件会离开系统边界，把报文原文与凭据引用一起带出去
 * 不是排障需要的信息量；登记时刻也不在导出里 —— 审计列由 BaseEntity 承载，全仓共用不能加注解。
 *
 * @author bory
 */
@TableName("api_outbound_task")
public class ApiOutboundTask extends BaseEntity
{
    /** 雪花主键；对外标识也是它（19 位超过 JS 2^53，按数字下发会被 JSON.parse 静默改末位） */
    @TableId(value = "task_id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    @Excel(name = "任务号", sort = 1)
    private Long taskId;

    /** 业务来源：WEBHOOK/WORKFLOW/MANUAL */
    @Excel(name = "业务类型", sort = 3)
    private String bizType = "WEBHOOK";

    /** 业务单据号，排障串联用 */
    @Excel(name = "业务链路号", sort = 4)
    private String bizTraceId;

    /** 租户/部门维度；多租户隔离与配额的唯一依据 */
    @Excel(name = "租户", sort = 2)
    private String tenantId;

    /** 业务幂等键（单据号+动作），窗口内重复投递返回原任务 */
    @Excel(name = "幂等键", sort = 5)
    private String idempotencyKey;

    /** 目标协议 */
    private String targetScheme = "https";

    /** 归一化 host：限流/熔断/监控分组的唯一维度 */
    @Excel(name = "目标域名", sort = 6)
    private String targetHost;

    /** 目标端口 */
    private Integer targetPort;

    /** 已编码 path（不含 query） */
    @Excel(name = "目标路径", sort = 7)
    private String targetPath = "/";

    /** 结构化 query 的 JSON 文本；与 path 分离避免二次编码 */
    private String queryParams;

    /** HTTP 方法 */
    @Excel(name = "方法", sort = 8)
    private String httpMethod = "POST";

    /** 白名单内且不含凭据的请求头 JSON */
    private String requestHeaders;

    /** 请求体 Content-Type */
    private String bodyContentType;

    /** 请求体原文（上限由入口拦） */
    private String requestBody;

    /** 已发送字节的 sha256：签名与对账基准 */
    private String bodySha256;

    /** NONE/BEARER/HMAC_SHA256 等，与 ApiAuthStrategy.type() 严格一致 */
    private String authType = "NONE";

    /** 凭据引用，严禁明文 */
    private String credentialKey;

    /** 单次超时，夹在 200~30000 */
    private Integer timeoutMs = 10000;

    /** 最大尝试次数，夹在 1~20（与 DDL ck_outb_attempts 一致） */
    private Integer maxAttempts = 5;

    /** 状态机取值，见 OutboundStatus */
    @Excel(name = "状态", sort = 9, readConverterExp =
            "PENDING=待执行,RUNNING=执行中,RETRY_WAIT=等待重试,SUCCESS=已成功,"
                    + "FAILED_PERMANENT=永久失败,DEAD_LETTER=死信,CANCELLED=已取消")
    private String status = "PENDING";

    /** 已领取次数（领取时 +1，本地限流会退回去） */
    @Excel(name = "已尝试", sort = 10)
    private Integer attemptNo = 0;

    /** 下次调度时刻；DATETIME(3) 防同秒重复捞取 */
    @Excel(name = "下次执行时刻", sort = 11, dateFormat = "yyyy-MM-dd HH:mm:ss")
    private Date nextRetryTime;

    /** 持有租约的消费者标识 */
    private String lockOwner;

    /** 本次领取的 fencing 令牌；结果写入必须带上它 */
    private String leaseToken;

    /** 租约到期时刻，到期由巡检回收 */
    private Date lockUntil;

    /** 最近一次状态码 */
    @Excel(name = "HTTP状态码", sort = 12)
    private Integer lastStatusCode;

    /** 最近一次结局（OutboundOutcome 名） */
    @Excel(name = "最近结局", sort = 13)
    private String lastOutcome;

    /** 机器可读错误码 */
    @Excel(name = "错误码", sort = 14)
    private String lastErrorCode;

    /** 脱敏文案，不放堆栈与内网地址 */
    @Excel(name = "错误信息", sort = 15, wrapText = true, width = 40)
    private String lastErrorMsg;

    /** 429 Retry-After 解析结果（已夹取） */
    private Integer lastRetryAfterMs;

    /** 最近一次响应字节数 */
    private Integer responseBytes;

    /** 响应是否被截断：0 否 1 是 */
    @Excel(name = "响应截断", sort = 16, readConverterExp = "0=否,1=是")
    private Integer responseTruncated = 0;

    /** 最近一次耗时 */
    @Excel(name = "耗时(ms)", sort = 17)
    private Integer durationMs;

    public Long getTaskId()
    {
        return taskId;
    }

    public void setTaskId(Long taskId)
    {
        this.taskId = taskId;
    }

    public String getBizType()
    {
        return bizType;
    }

    public void setBizType(String bizType)
    {
        this.bizType = bizType;
    }

    public String getBizTraceId()
    {
        return bizTraceId;
    }

    public void setBizTraceId(String bizTraceId)
    {
        this.bizTraceId = bizTraceId;
    }

    public String getTenantId()
    {
        return tenantId;
    }

    public void setTenantId(String tenantId)
    {
        this.tenantId = tenantId;
    }

    public String getIdempotencyKey()
    {
        return idempotencyKey;
    }

    public void setIdempotencyKey(String idempotencyKey)
    {
        this.idempotencyKey = idempotencyKey;
    }

    public String getTargetScheme()
    {
        return targetScheme;
    }

    public void setTargetScheme(String targetScheme)
    {
        this.targetScheme = targetScheme;
    }

    public String getTargetHost()
    {
        return targetHost;
    }

    public void setTargetHost(String targetHost)
    {
        this.targetHost = targetHost;
    }

    public Integer getTargetPort()
    {
        return targetPort;
    }

    public void setTargetPort(Integer targetPort)
    {
        this.targetPort = targetPort;
    }

    public String getTargetPath()
    {
        return targetPath;
    }

    public void setTargetPath(String targetPath)
    {
        this.targetPath = targetPath;
    }

    public String getQueryParams()
    {
        return queryParams;
    }

    public void setQueryParams(String queryParams)
    {
        this.queryParams = queryParams;
    }

    public String getHttpMethod()
    {
        return httpMethod;
    }

    public void setHttpMethod(String httpMethod)
    {
        this.httpMethod = httpMethod;
    }

    public String getRequestHeaders()
    {
        return requestHeaders;
    }

    public void setRequestHeaders(String requestHeaders)
    {
        this.requestHeaders = requestHeaders;
    }

    public String getBodyContentType()
    {
        return bodyContentType;
    }

    public void setBodyContentType(String bodyContentType)
    {
        this.bodyContentType = bodyContentType;
    }

    public String getRequestBody()
    {
        return requestBody;
    }

    public void setRequestBody(String requestBody)
    {
        this.requestBody = requestBody;
    }

    public String getBodySha256()
    {
        return bodySha256;
    }

    public void setBodySha256(String bodySha256)
    {
        this.bodySha256 = bodySha256;
    }

    public String getAuthType()
    {
        return authType;
    }

    public void setAuthType(String authType)
    {
        this.authType = authType;
    }

    public String getCredentialKey()
    {
        return credentialKey;
    }

    public void setCredentialKey(String credentialKey)
    {
        this.credentialKey = credentialKey;
    }

    public Integer getTimeoutMs()
    {
        return timeoutMs;
    }

    public void setTimeoutMs(Integer timeoutMs)
    {
        this.timeoutMs = timeoutMs;
    }

    public Integer getMaxAttempts()
    {
        return maxAttempts;
    }

    public void setMaxAttempts(Integer maxAttempts)
    {
        this.maxAttempts = maxAttempts;
    }

    public String getStatus()
    {
        return status;
    }

    public void setStatus(String status)
    {
        this.status = status;
    }

    public Integer getAttemptNo()
    {
        return attemptNo;
    }

    public void setAttemptNo(Integer attemptNo)
    {
        this.attemptNo = attemptNo;
    }

    public Date getNextRetryTime()
    {
        return nextRetryTime;
    }

    public void setNextRetryTime(Date nextRetryTime)
    {
        this.nextRetryTime = nextRetryTime;
    }

    public String getLockOwner()
    {
        return lockOwner;
    }

    public void setLockOwner(String lockOwner)
    {
        this.lockOwner = lockOwner;
    }

    public String getLeaseToken()
    {
        return leaseToken;
    }

    public void setLeaseToken(String leaseToken)
    {
        this.leaseToken = leaseToken;
    }

    public Date getLockUntil()
    {
        return lockUntil;
    }

    public void setLockUntil(Date lockUntil)
    {
        this.lockUntil = lockUntil;
    }

    public Integer getLastStatusCode()
    {
        return lastStatusCode;
    }

    public void setLastStatusCode(Integer lastStatusCode)
    {
        this.lastStatusCode = lastStatusCode;
    }

    public String getLastOutcome()
    {
        return lastOutcome;
    }

    public void setLastOutcome(String lastOutcome)
    {
        this.lastOutcome = lastOutcome;
    }

    public String getLastErrorCode()
    {
        return lastErrorCode;
    }

    public void setLastErrorCode(String lastErrorCode)
    {
        this.lastErrorCode = lastErrorCode;
    }

    public String getLastErrorMsg()
    {
        return lastErrorMsg;
    }

    public void setLastErrorMsg(String lastErrorMsg)
    {
        this.lastErrorMsg = lastErrorMsg;
    }

    public Integer getLastRetryAfterMs()
    {
        return lastRetryAfterMs;
    }

    public void setLastRetryAfterMs(Integer lastRetryAfterMs)
    {
        this.lastRetryAfterMs = lastRetryAfterMs;
    }

    public Integer getResponseBytes()
    {
        return responseBytes;
    }

    public void setResponseBytes(Integer responseBytes)
    {
        this.responseBytes = responseBytes;
    }

    public Integer getResponseTruncated()
    {
        return responseTruncated;
    }

    public void setResponseTruncated(Integer responseTruncated)
    {
        this.responseTruncated = responseTruncated;
    }

    public Integer getDurationMs()
    {
        return durationMs;
    }

    public void setDurationMs(Integer durationMs)
    {
        this.durationMs = durationMs;
    }

}
