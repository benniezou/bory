export const TRACE_ID_HEADER = 'X-Trace-Id'

const SAFE_TRACE_ID = /^[A-Za-z0-9._-]{1,64}$/

export function isSafeTraceId(value: unknown): value is string {
  return typeof value === 'string' && SAFE_TRACE_ID.test(value)
}

export function generateTraceId(): string {
  const cryptoApi = globalThis.crypto as Crypto | undefined
  if (cryptoApi && typeof cryptoApi.randomUUID === 'function') {
    return cryptoApi.randomUUID().replace(/-/g, '')
  }
  return `${Date.now().toString(36)}${Math.random().toString(36).slice(2, 14)}`
}

function readHeader(headers: any, name: string): string | undefined {
  if (!headers) return undefined
  if (typeof headers.get === 'function') {
    const value = headers.get(name) ?? headers.get(name.toLowerCase())
    if (typeof value === 'string' && value.trim() !== '') return value.trim()
  }
  if (typeof headers === 'object') {
    const lower = name.toLowerCase()
    for (const key of Object.keys(headers)) {
      if (key.toLowerCase() !== lower) continue
      const value = headers[key]
      if (typeof value === 'string' && value.trim() !== '') return value.trim()
    }
  }
  return undefined
}

export function resolveRequestTraceId(headers?: any): string {
  const existing = readHeader(headers, TRACE_ID_HEADER)
  if (isSafeTraceId(existing)) return existing
  return generateTraceId()
}

export function readTraceIdFromHeaders(headers?: any): string | undefined {
  const value = readHeader(headers, TRACE_ID_HEADER)
  return isSafeTraceId(value) ? value : undefined
}

export function withTraceSuffix(message: string, traceId?: string): string {
  if (!message || !traceId) return message
  if (message.includes(traceId)) return message
  return `${message}（追踪号：${traceId}）`
}
