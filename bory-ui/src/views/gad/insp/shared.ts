import { ElMessage } from 'element-plus'
import { normalizeError } from '@/utils/gad/common/error-normalizer'
import type { InspRow } from '@/types/gad/insp'

export function errorMessage(error: unknown): string {
  const normalized = normalizeError(error)
  return normalized.traceId === undefined
    ? normalized.message
    : `${normalized.message}（追踪号 ${normalized.traceId}）`
}

export function notifyError(error: unknown): void {
  ElMessage.error(errorMessage(error))
}

export function prettyJson(value: unknown): string {
  if (value === null || value === undefined) return ''
  if (typeof value === 'string') {
    const text = value.trim()
    if (!text) return ''
    try {
      return JSON.stringify(JSON.parse(text), null, 2)
    } catch {
      return text
    }
  }
  return JSON.stringify(value, null, 2)
}

export function parseJsonText<T>(text: string, fallback: T, label: string): T | null {
  const trimmed = text.trim()
  if (!trimmed) return fallback
  try {
    return JSON.parse(trimmed) as T
  } catch {
    ElMessage.error(`${label} 不是合法 JSON`)
    return null
  }
}

export function parseJsonArray(text: string, label: string): InspRow[] | null {
  const parsed = parseJsonText<unknown>(text, [], label)
  if (parsed === null) return null
  if (!Array.isArray(parsed)) {
    ElMessage.error(`${label} 必须是 JSON 数组`)
    return null
  }
  return parsed as InspRow[]
}

export function detailArray(value: unknown): InspRow[] {
  if (Array.isArray(value)) return value as InspRow[]
  return []
}

export function detailRecord(value: unknown): Record<string, any> {
  if (value && typeof value === 'object' && !Array.isArray(value)) {
    return value as Record<string, any>
  }
  return {}
}

export function idText(value: unknown): string {
  if (value === null || value === undefined) return ''
  return String(value)
}

export function flagText(value: unknown): string {
  if (value === 1 || value === true || value === '1' || value === 'true') return '是'
  return '否'
}
