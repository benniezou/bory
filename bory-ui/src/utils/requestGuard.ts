export interface RequestToken {
  readonly signal: AbortSignal
  readonly sequence: number
}

export interface RequestGuard {
  begin: () => RequestToken
  cancel: () => void
  isCurrent: (token: RequestToken | null | undefined) => boolean
}

export function isRequestAborted(error: unknown, signal?: AbortSignal): boolean {
  if (signal?.aborted) return true
  if (!error || typeof error !== 'object') return false
  const candidate = error as { name?: string; code?: string; message?: string }
  return candidate.name === 'AbortError' ||
    candidate.name === 'CanceledError' ||
    candidate.code === 'ERR_CANCELED' ||
    candidate.message === 'canceled'
}

export function createRequestGuard(): RequestGuard {
  let sequence = 0
  let controller: AbortController | null = null

  function begin(): RequestToken {
    sequence += 1
    controller?.abort()
    const next = new AbortController()
    controller = next
    return { signal: next.signal, sequence }
  }

  function cancel(): void {
    sequence += 1
    controller?.abort()
    controller = null
  }

  function isCurrent(token: RequestToken | null | undefined): boolean {
    return Boolean(token && token.sequence === sequence && !token.signal.aborted)
  }

  return { begin, cancel, isCurrent }
}
