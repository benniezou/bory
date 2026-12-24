import type { PageDomain } from "../../common"

/** 外呼任务状态（与后端 OutboundStatus 枚举严格同名，不另立一套） */
export type OutboundTaskStatus =
  | "PENDING"
  | "RUNNING"
  | "RETRY_WAIT"
  | "SUCCESS"
  | "FAILED_PERMANENT"
  | "DEAD_LETTER"
  | "CANCELLED"

/** 外呼任务分页查询参数（后端以实体字段作为查询条件） */
export interface OutboundTaskQueryParams extends PageDomain {
  /** 状态机取值 */
  status?: string
  /** 租户/部门维度 */
  tenantId?: string
  /** 业务来源：WEBHOOK/WORKFLOW/MANUAL */
  bizType?: string
  /** 业务单据号 */
  bizTraceId?: string
  /** 目标 host */
  targetHost?: string
  /** 业务幂等键 */
  idempotencyKey?: string
}

/** 外呼任务（后端 ApiOutboundTask，主键经 ToStringSerializer 下发为字符串） */
export interface OutboundTask {
  /** 雪花主键（JSON 为字符串，19 位超出 JS 安全整数） */
  taskId?: number | string
  /** 业务来源 */
  bizType?: string
  /** 业务单据号 */
  bizTraceId?: string
  /** 租户标识 */
  tenantId?: string
  /** 业务幂等键 */
  idempotencyKey?: string
  /** 目标协议 */
  targetScheme?: string
  /** 归一化 host */
  targetHost?: string
  /** 目标端口 */
  targetPort?: number
  /** 已编码 path（不含 query） */
  targetPath?: string
  /** 结构化 query 的 JSON 文本 */
  queryParams?: string
  /** HTTP 方法 */
  httpMethod?: string
  /** 请求头 JSON 文本 */
  requestHeaders?: string
  /** 请求体 Content-Type */
  bodyContentType?: string
  /** 请求体原文 */
  requestBody?: string
  /** 已发送字节的 sha256 */
  bodySha256?: string
  /** 认证类型 */
  authType?: string
  /** 凭据引用（非明文） */
  credentialKey?: string
  /** 单次超时 */
  timeoutMs?: number
  /** 最大尝试次数 */
  maxAttempts?: number
  /** 状态机取值 */
  status?: string
  /** 已领取次数 */
  attemptNo?: number
  /** 下次调度时刻 */
  nextRetryTime?: string
  /** 持有租约的消费者标识 */
  lockOwner?: string
  /** 租约到期时刻 */
  lockUntil?: string
  /** 最近一次状态码 */
  lastStatusCode?: number
  /** 最近一次结局 */
  lastOutcome?: string
  /** 机器可读错误码 */
  lastErrorCode?: string
  /** 脱敏错误文案 */
  lastErrorMsg?: string
  /** 最近一次 Retry-After */
  lastRetryAfterMs?: number
  /** 最近一次响应字节数 */
  responseBytes?: number
  /** 响应是否截断（0/1） */
  responseTruncated?: number
  /** 最近一次耗时 */
  durationMs?: number
  /** 备注 */
  remark?: string
  /** 创建人 */
  createBy?: string
  /** 创建时间 */
  createTime?: string
  /** 更新人 */
  updateBy?: string
  /** 更新时间 */
  updateTime?: string
}

/** 单次外呼尝试轨迹（后端 ApiOutboundAttempt） */
export interface OutboundAttempt {
  attemptId?: number | string
  taskId?: number | string
  attemptNo?: number
  startedTime?: string
  finishedTime?: string
  statusCode?: number
  outcome?: string
  errorCode?: string
  durationMs?: number
  responseBytes?: number
  truncated?: number
  retryAfterMs?: number
  requestSha256?: string
  workerId?: string
  gmtCreate?: string
}

/** 运维页状态分布卡片（后端 /outbound/task/stats） */
export interface OutboundStats {
  pending?: number
  running?: number
  retryWait?: number
  deadLetter?: number
  failedPermanent?: number
}

/** 手工投递请求体（后端 ApiOutboundTaskController.SubmitRequest） */
export interface OutboundSubmitForm {
  tenantId?: string
  bizType?: string
  bizTraceId?: string
  idempotencyKey?: string
  url?: string
  method?: string
  headers?: Record<string, string>
  queryParams?: Record<string, unknown>
  body?: unknown
  timeoutMs?: number
  authType?: string
  credentialKey?: string
  maxAttempts?: number
}

/** 立即执行的返回体 */
export interface OutboundExecuteResult {
  taskId?: string
  success?: boolean
  outcome?: string
  statusCode?: number
  errorCode?: string
  errorMessage?: string
  durationMs?: number
  truncated?: boolean
  status?: string
}
