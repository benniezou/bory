export type StorageKind = 'local' | 'session'

export type StorageFailureReason = 'unavailable' | 'security' | 'quota-exceeded' | 'unknown'

export type StorageResult<T> =
  | { ok: true; value: T }
  | { ok: false; reason: StorageFailureReason; errorName?: string }

const memoryFallback: Record<StorageKind, Map<string, string>> = {
  local: new Map(),
  session: new Map()
}

function getStorageWithError(kind: StorageKind): { storage: Storage | null; error?: unknown } {
  if (typeof window === 'undefined') {
    return { storage: null }
  }
  try {
    const storage = kind === 'session' ? window.sessionStorage : window.localStorage
    if (!storage) {
      return { storage: null }
    }
    return { storage }
  } catch (error) {
    return { storage: null, error }
  }
}

function errorNameOf(error: unknown): string | undefined {
  if (error && typeof error === 'object' && 'name' in error) {
    const name = (error as { name?: unknown }).name
    return typeof name === 'string' ? name : undefined
  }
  return undefined
}

function classifyError(error: unknown): { reason: StorageFailureReason; errorName?: string } {
  const errorName = errorNameOf(error)
  if (errorName === 'SecurityError') {
    return { reason: 'security', errorName }
  }
  const code = error && typeof error === 'object' && 'code' in error
    ? (error as { code?: unknown }).code
    : undefined
  if (
    errorName === 'QuotaExceededError' ||
    errorName === 'NS_ERROR_DOM_QUOTA_REACHED' ||
    code === 22 ||
    code === 1014
  ) {
    return { reason: 'quota-exceeded', errorName }
  }
  return { reason: 'unknown', errorName }
}

function warnFailure(action: string, kind: StorageKind, key: string, reason: StorageFailureReason, errorName?: string): void {
  // 仅记录 key / 原因 / 错误名，绝不记录存储值
  console.warn('[safeStorage]', action, kind, { key, reason, errorName })
}

export function safeGetItem(key: string, kind: StorageKind = 'local'): StorageResult<string | null> {
  const fallback = memoryFallback[kind]
  if (fallback.has(key)) {
    return { ok: true, value: fallback.get(key) ?? null }
  }
  const { storage, error } = getStorageWithError(kind)
  if (!storage) {
    if (error) {
      const classified = classifyError(error)
      warnFailure('get', kind, key, classified.reason, classified.errorName)
      return { ok: false, reason: classified.reason, errorName: classified.errorName }
    }
    return { ok: false, reason: 'unavailable' }
  }
  try {
    return { ok: true, value: storage.getItem(key) }
  } catch (error) {
    const classified = classifyError(error)
    warnFailure('get', kind, key, classified.reason, classified.errorName)
    return { ok: false, reason: classified.reason, errorName: classified.errorName }
  }
}

export function safeSetItem(key: string, value: string, kind: StorageKind = 'local'): StorageResult<boolean> {
  const { storage, error } = getStorageWithError(kind)
  if (!storage) {
    if (error) {
      const classified = classifyError(error)
      memoryFallback[kind].set(key, value)
      warnFailure('set', kind, key, classified.reason, classified.errorName)
      return { ok: false, reason: classified.reason, errorName: classified.errorName }
    }
    memoryFallback[kind].set(key, value)
    warnFailure('set', kind, key, 'unavailable')
    return { ok: false, reason: 'unavailable' }
  }
  try {
    storage.setItem(key, value)
    memoryFallback[kind].delete(key)
    return { ok: true, value: true }
  } catch (error) {
    const classified = classifyError(error)
    memoryFallback[kind].set(key, value)
    warnFailure('set', kind, key, classified.reason, classified.errorName)
    return { ok: false, reason: classified.reason, errorName: classified.errorName }
  }
}

export function safeRemoveItem(key: string, kind: StorageKind = 'local'): StorageResult<boolean> {
  const fallback = memoryFallback[kind]
  const hadFallback = fallback.delete(key)
  const { storage, error } = getStorageWithError(kind)
  if (!storage) {
    if (error) {
      const classified = classifyError(error)
      warnFailure('remove', kind, key, classified.reason, classified.errorName)
      return { ok: false, reason: classified.reason, errorName: classified.errorName }
    }
    if (hadFallback) {
      return { ok: true, value: true }
    }
    return { ok: false, reason: 'unavailable' }
  }
  try {
    storage.removeItem(key)
    return { ok: true, value: true }
  } catch (error) {
    const classified = classifyError(error)
    warnFailure('remove', kind, key, classified.reason, classified.errorName)
    return { ok: false, reason: classified.reason, errorName: classified.errorName }
  }
}
