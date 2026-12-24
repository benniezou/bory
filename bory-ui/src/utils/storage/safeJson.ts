import { safeGetItem, type StorageFailureReason, type StorageKind } from './safeStorage'

export type SafeParseFailureReason =
  | 'empty'
  | 'invalid-json'
  | 'invalid-shape'
  | 'version-mismatch'
  | 'storage-unavailable'
  | 'security'
  | 'unknown'

export type SafeParseResult<T> =
  | { ok: true; value: T }
  | { ok: false; value: T; reason: SafeParseFailureReason; errorName?: string }

export interface SafeParseOptions<T = unknown> {
  validate?: (value: unknown) => boolean
  version?: number
  fallback?: T
  warn?: boolean
  key?: string
  kind?: StorageKind
}

type SafeGetJsonOptions<T> = SafeParseOptions<T> & {
  fallback?: T
}

function isPlainObject(value: unknown): value is Record<string, unknown> {
  return Object.prototype.toString.call(value) === '[object Object]'
}

function warnParseFailure(options: SafeParseOptions<any> | undefined, reason: SafeParseFailureReason, errorName?: string): void {
  if (options?.warn === false) return
  if (reason === 'empty') return
  console.warn('[safeJson]', 'parse failed', {
    key: options?.key,
    kind: options?.kind ?? 'local',
    reason,
    errorName
  })
}

function fallbackOf<T>(options: SafeParseOptions<T> | undefined): T {
  if (options && Object.prototype.hasOwnProperty.call(options, 'fallback')) {
    return options.fallback as T
  }
  return undefined as T
}

function failure<T>(
  reason: SafeParseFailureReason,
  options: SafeParseOptions<T> | undefined,
  errorName?: string
): SafeParseResult<T> {
  warnParseFailure(options, reason, errorName)
  return { ok: false, value: fallbackOf(options), reason, errorName }
}

export function safeParse<T = unknown>(
  raw: string | null | undefined,
  options?: SafeParseOptions<T>
): SafeParseResult<T> {
  if (raw == null || raw === '') {
    return failure('empty', options)
  }

  let parsed: unknown
  try {
    parsed = JSON.parse(raw)
  } catch (error) {
    return failure('invalid-json', options, error instanceof Error ? error.name : undefined)
  }

  let value: unknown = parsed
  if (options?.version !== undefined) {
    if (!isPlainObject(parsed) || parsed.__v !== options.version || !('data' in parsed)) {
      return failure('version-mismatch', options)
    }
    value = parsed.data
  }

  if (options?.validate) {
    try {
      if (!options.validate(value)) {
        return failure('invalid-shape', options)
      }
    } catch (error) {
      return failure('invalid-shape', options, error instanceof Error ? error.name : undefined)
    }
  }

  return { ok: true, value: value as T }
}

function mapStorageReason(reason: StorageFailureReason): SafeParseFailureReason {
  switch (reason) {
    case 'security':
      return 'security'
    case 'unavailable':
    case 'quota-exceeded':
      return 'storage-unavailable'
    default:
      return 'unknown'
  }
}

export function safeGetJSON<T = unknown>(
  key: string,
  options?: SafeGetJsonOptions<T>
): SafeParseResult<T> {
  const kind = options?.kind ?? 'local'
  const result = safeGetItem(key, kind)
  const parseOptions: SafeParseOptions<T> = { ...options, key, kind }
  if (!result.ok) {
    return failure(mapStorageReason(result.reason), parseOptions, result.errorName)
  }
  return safeParse<T>(result.value, parseOptions)
}
