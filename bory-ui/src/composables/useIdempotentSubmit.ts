import { ElMessage } from 'element-plus'
import { ref, type Ref } from 'vue'
import type { DocActionType } from '@/store/modules/tagsView'

export interface IdempotentSubmitContext {
  idempotencyKey: string
  headers: Record<string, string>
  attemptSeq: number
  lockKey: string
}

export type IdempotentSubmitExecutor<P, R> = (payload: P, context: IdempotentSubmitContext) => Promise<R> | R

export interface IdempotentSubmitCallOptions<R, P> {
  onSuccess?: (result: R, payload: P, context: IdempotentSubmitContext) => void | Promise<void>
  onError?: (error: any, payload: P, context: IdempotentSubmitContext) => void | Promise<void>
}

export interface IdempotentSubmitOptions<P, R> {
  docType: string | ((payload: P) => string)
  docId?: string | number | ((payload: P) => string | number | null | undefined)
  action: DocActionType
  duplicateMessage?: string
  resetOnError?: (error: any) => boolean
  onSuccess?: (result: R, payload: P, context: IdempotentSubmitContext) => void | Promise<void>
  onError?: (error: any, payload: P, context: IdempotentSubmitContext) => void | Promise<void>
}

export type IdempotentSubmitOutcome<R> =
  | { executed: true; result: R }
  | { executed: false; reason: 'inflight' }

interface InflightLockEntry {
  startedAt: number
  promise: Promise<unknown>
  duplicateNotified: boolean
}

interface PendingKeyEntry {
  signature: string
  key: string
  attemptSeq: number
}

const inflightLocks = new Map<string, InflightLockEntry>()
const pendingIdempotencyKeys = new Map<string, PendingKeyEntry>()
const attemptSeqRegistry = new Map<string, number>()
const sessionNonce = (() => {
  try {
    if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
      return crypto.randomUUID().slice(0, 8)
    }
  } catch {
    // 非安全上下文降级为随机串
  }
  return Math.random().toString(36).slice(2, 10)
})()

function normalizeDocId(value: unknown): string {
  if (value === null || value === undefined) return 'new'
  const text = String(value).trim()
  return text || 'new'
}

function stableStringify(value: unknown): string {
  if (value === null || typeof value !== 'object') {
    const serialized = JSON.stringify(value)
    return serialized === undefined ? 'undefined' : serialized
  }
  if (Array.isArray(value)) {
    return `[${value.map((item) => stableStringify(item)).join(',')}]`
  }
  const record = value as Record<string, unknown>
  const entries = Object.keys(record)
    .sort()
    .map((key) => `${JSON.stringify(key)}:${stableStringify(record[key])}`)
  return `{${entries.join(',')}}`
}

function hashString(input: string): string {
  let h1 = 0x811c9dc5
  let h2 = 0x9e3779b1
  for (let i = 0; i < input.length; i += 1) {
    const code = input.charCodeAt(i)
    h1 ^= code
    h1 = Math.imul(h1, 0x01000193)
    h2 ^= code + i
    h2 = Math.imul(h2, 0x85ebca6b)
  }
  return `${(h1 >>> 0).toString(16).padStart(8, '0')}${(h2 >>> 0).toString(16).padStart(8, '0')}`
}

function isBusinessRejection(error: any): boolean {
  const candidates = [
    Number(error?.response?.data?.code ?? NaN),
    Number(error?.code ?? NaN),
    Number(error?.response?.status ?? NaN),
    Number(error?.status ?? NaN)
  ]
  return candidates.some((code) => code === 400 || code === 409 || code === 422)
}

export function useIdempotentSubmit<P = any, R = any>(options: IdempotentSubmitOptions<P, R>) {
  const submitting = ref(false) as Ref<boolean>
  let activeCount = 0

  function resolveTarget(payload: P) {
    const rawType = typeof options.docType === 'function' ? options.docType(payload) : options.docType
    const docType = String(rawType ?? '').trim() || 'doc'
    const rawId = typeof options.docId === 'function' ? options.docId(payload) : options.docId
    const docId = normalizeDocId(rawId)
    return { docType, docId, lockKey: `${options.action}:${docType}:${docId}` }
  }

  async function submit(
    payload: P,
    executor: IdempotentSubmitExecutor<P, R>,
    callOptions: IdempotentSubmitCallOptions<R, P> = {}
  ): Promise<IdempotentSubmitOutcome<R>> {
    const { docType, docId, lockKey } = resolveTarget(payload)
    const existing = inflightLocks.get(lockKey)
    if (existing) {
      if (!existing.duplicateNotified) {
        existing.duplicateNotified = true
        ElMessage.warning(options.duplicateMessage ?? '操作正在处理中，请勿重复提交')
      }
      return { executed: false, reason: 'inflight' }
    }

    const payloadDigest = hashString(stableStringify(payload ?? null))
    const signature = `${options.action}:${docType}:${docId}:${payloadDigest}`
    let pendingKey = pendingIdempotencyKeys.get(lockKey)
    if (!pendingKey || pendingKey.signature !== signature) {
      const base = signature
      const attemptSeq = (attemptSeqRegistry.get(base) || 0) + 1
      attemptSeqRegistry.set(base, attemptSeq)
      pendingKey = {
        signature,
        key: `bory:${options.action}:${docType}:${docId}:${payloadDigest}:${sessionNonce}:${attemptSeq}`,
        attemptSeq
      }
      pendingIdempotencyKeys.set(lockKey, pendingKey)
    }
    const context: IdempotentSubmitContext = {
      idempotencyKey: pendingKey.key,
      headers: { 'X-Idempotency-Key': pendingKey.key },
      attemptSeq: pendingKey.attemptSeq,
      lockKey
    }
    const entry: InflightLockEntry = {
      startedAt: Date.now(),
      promise: Promise.resolve(),
      duplicateNotified: false
    }
    inflightLocks.set(lockKey, entry)
    activeCount += 1
    submitting.value = true

    let succeeded = false
    const execution = Promise.resolve().then(async () => {
      const result = await executor(payload, context)
      succeeded = true
      const currentPending = pendingIdempotencyKeys.get(lockKey)
      if (currentPending && currentPending.key === context.idempotencyKey) {
        pendingIdempotencyKeys.delete(lockKey)
      }
      const successHook = callOptions.onSuccess ?? options.onSuccess
      if (successHook) await successHook(result, payload, context)
      return result
    })
    entry.promise = execution

    try {
      const result = await execution
      return { executed: true, result }
    } catch (error) {
      if (!succeeded) {
        const shouldReset = options.resetOnError ?? isBusinessRejection
        if (shouldReset(error)) {
          const currentPending = pendingIdempotencyKeys.get(lockKey)
          if (currentPending && currentPending.key === context.idempotencyKey) {
            pendingIdempotencyKeys.delete(lockKey)
          }
        }
        const errorHook = callOptions.onError ?? options.onError
        if (errorHook) {
          try {
            await errorHook(error, payload, context)
          } catch {
            // 保留原始业务异常
          }
        }
      }
      throw error
    } finally {
      if (inflightLocks.get(lockKey) === entry) inflightLocks.delete(lockKey)
      activeCount = Math.max(0, activeCount - 1)
      submitting.value = activeCount > 0
    }
  }

  function resolveLockKey(payload: P): string {
    return resolveTarget(payload).lockKey
  }

  function resetIdempotencyKey(payload?: P): void {
    const { lockKey } = resolveTarget(payload as P)
    pendingIdempotencyKeys.delete(lockKey)
  }

  return {
    submit,
    submitting,
    resolveLockKey,
    resetIdempotencyKey
  }
}
