export type RequestGuidanceKind =
  | 'FORBIDDEN'
  | 'SESSION_EXPIRED'
  | 'STATUS_CONFLICT'
  | 'LOCK_CONFLICT'
  | 'NOT_FOUND'
  | 'TIMEOUT'
  | 'NETWORK'
  | 'UNKNOWN'

export interface RequestGuidanceAction {
  key: 'refresh' | 'detail' | 'upstream'
  label: string
  path?: string
}

export interface RequestErrorGuidance {
  kind: RequestGuidanceKind
  title: string
  reason: string
  message: string
  httpStatus?: number
  code?: string | number
  bizCode?: string
  traceId?: string
  currentStatus?: string
  currentStatusLabel?: string
  actions: RequestGuidanceAction[]
}

export interface RequestGuidanceContext {
  docLabel?: string
  currentStatus?: string
  statusLabels?: Record<string, string>
  canOpenDetail?: boolean
  upstream?: { label?: string; path?: string }
}

const DEFAULT_STATUS_LABELS: Record<string, string> = {
  DRAFT: '草稿',
  COMPLETED: '已完成',
  CANCELLED: '已作废'
}

function isRecord(value: unknown): value is Record<string, any> {
  return typeof value === 'object' && value !== null && !Array.isArray(value)
}

function pickString(...values: unknown[]): string {
  for (const value of values) {
    if (typeof value === 'string' && value.trim() !== '') return value.trim()
  }
  return ''
}

const SAFE_TRACE_ID = /^[A-Za-z0-9._-]{1,64}$/

function readHeaderTraceId(headers: any): string | undefined {
  if (!headers) return undefined
  let raw: unknown
  if (typeof headers.get === 'function') {
    raw = headers.get('X-Trace-Id') ?? headers.get('x-trace-id')
  } else if (typeof headers === 'object') {
    const key = Object.keys(headers).find((item) => item.toLowerCase() === 'x-trace-id')
    raw = key ? headers[key] : undefined
  }
  const value = typeof raw === 'string' ? raw.trim() : ''
  return SAFE_TRACE_ID.test(value) ? value : undefined
}

export function getTransferStatusLabel(status?: string, labels?: Record<string, string>): string {
  if (!status) return ''
  return labels?.[status] || DEFAULT_STATUS_LABELS[status] || status
}

export function resolveErrorTraceId(error: unknown): string | undefined {
  if (!isRecord(error)) return undefined
  const direct = pickString(error.traceId)
  if (direct) return direct
  const payload = isRecord(error.responseData)
    ? error.responseData
    : isRecord(error.response?.data)
      ? error.response.data
      : {}
  const fromPayload = pickString(payload.traceId)
  if (fromPayload) return fromPayload
  return readHeaderTraceId(error.response?.headers) ||
    readHeaderTraceId(error.headers)
}

export function resolveRequestGuidance(
  error: unknown,
  context: RequestGuidanceContext = {}
): RequestErrorGuidance {
  const source = isRecord(error) ? error : {}
  const response = isRecord(source.response) ? source.response : {}
  const payload = isRecord(source.responseData)
    ? source.responseData
    : isRecord(response.data)
      ? response.data
      : {}

  const message = pickString(payload.msg, payload.message, source.message) || '操作失败，请稍后重试'
  const numericCode = typeof source.code === 'number' ? source.code : Number(source.code)
  const httpStatus = typeof source.httpStatus === 'number'
    ? source.httpStatus
    : typeof response.status === 'number'
      ? response.status
      : Number.isFinite(numericCode) && numericCode >= 400 && numericCode <= 599
        ? numericCode
        : undefined
  const bizCode = pickString(source.bizCode, payload.bizCode)
  const traceId = resolveErrorTraceId(source)
  const docLabel = context.docLabel || '单据'

  const statusMatch = message.match(/当前状态[：:]\s*([A-Za-z0-9_-]+)/)
  const currentStatus = context.currentStatus || pickString(payload.currentStatus, statusMatch?.[1])
  const currentStatusLabel = currentStatus
    ? getTransferStatusLabel(currentStatus, context.statusLabels)
    : undefined

  const isForbidden = httpStatus === 403 || numericCode === 403 || pickString(source.code) === '403'
  const isSession = httpStatus === 401 || numericCode === 401 || pickString(source.code) === '401' || source.isSessionInvalid === true
  const isNotFound = httpStatus === 404 || numericCode === 404
  const isTimeout = source.code === 'ECONNABORTED' || source.code === 'ETIMEDOUT' || /timeout|超时/i.test(message)
  const isNetwork = source.code === 'ERR_NETWORK' || /Network Error|网络/i.test(message)
  const lockLike = bizCode === 'BIZ_CONFLICT' || bizCode === 'BIZ_PROCESSING' ||
    /锁|其他操作处理|并发|稍后刷新重试/.test(message)
  const stateLike = bizCode === 'STATE_INVALID' ||
    httpStatus === 409 ||
    numericCode === 409 ||
    Boolean(statusMatch) ||
    /当前状态|仅草稿|状态冲突|状态已变化|不允许作废|不允许编辑|已被其他操作修改/.test(message)

  const base = { message, httpStatus, code: source.code, bizCode: bizCode || undefined, traceId }

  if (isSession) {
    return {
      ...base,
      kind: 'SESSION_EXPIRED',
      title: '登录状态已过期',
      reason: '登录状态已过期，请重新登录后再继续操作。',
      actions: []
    }
  }
  if (isForbidden) {
    return {
      ...base,
      kind: 'FORBIDDEN',
      title: '无操作权限',
      reason: `当前账号缺少该操作的菜单或按钮权限，无法操作${docLabel}。${message}`,
      actions: []
    }
  }
  if (stateLike && !lockLike) {
    const statusText = currentStatus
      ? `${docLabel}当前状态：${currentStatusLabel}`
      : `${docLabel}状态已发生变化`
    return {
      ...base,
      kind: 'STATUS_CONFLICT',
      title: '单据状态冲突',
      reason: `${statusText}。${message}`,
      currentStatus: currentStatus || undefined,
      currentStatusLabel: currentStatusLabel || undefined,
      actions: buildConflictActions(context)
    }
  }
  if (stateLike || lockLike) {
    return {
      ...base,
      kind: 'LOCK_CONFLICT',
      title: '并发处理冲突',
      reason: `数据正在被其他操作处理或已被更新，请刷新最新数据后重试。${message}`,
      currentStatus: currentStatus || undefined,
      currentStatusLabel: currentStatusLabel || undefined,
      actions: buildConflictActions(context)
    }
  }
  if (isNotFound) {
    return {
      ...base,
      kind: 'NOT_FOUND',
      title: '单据不存在',
      reason: `${message}，可能已被删除或不在当前数据范围内。`,
      actions: [{ key: 'refresh', label: '刷新列表' }]
    }
  }
  if (isTimeout) {
    return {
      ...base,
      kind: 'TIMEOUT',
      title: '请求超时',
      reason: '服务器可能仍在处理，请先刷新确认结果，请勿重复提交。',
      actions: [{ key: 'refresh', label: '刷新最新数据' }]
    }
  }
  if (isNetwork) {
    return {
      ...base,
      kind: 'NETWORK',
      title: '网络连接异常',
      reason: '无法连接业务服务，请检查网络或稍后重试。',
      actions: [{ key: 'refresh', label: '重新加载' }]
    }
  }
  return {
    ...base,
    kind: 'UNKNOWN',
    title: '操作失败',
    reason: message,
    actions: [{ key: 'refresh', label: '刷新最新数据' }]
  }
}

function buildConflictActions(context: RequestGuidanceContext): RequestGuidanceAction[] {
  const actions: RequestGuidanceAction[] = [{ key: 'refresh', label: '刷新最新数据' }]
  if (context.canOpenDetail) {
    actions.push({ key: 'detail', label: '查看当前单据' })
  }
  if (context.upstream) {
    actions.push({
      key: 'upstream',
      label: context.upstream.label || '查看上游单据',
      path: context.upstream.path
    })
  }
  return actions
}
