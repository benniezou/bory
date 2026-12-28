import { getCurrentInstance, onBeforeUnmount, ref } from 'vue'

export type BootstrapPhase = 'idle' | 'loading' | 'timed_out' | 'failed' | 'ready'

export const APP_BOOTSTRAP_TIMEOUT_MS = 5000

export interface BootstrapOptions {
  timeoutMs?: number
  loader: (signal: AbortSignal) => Promise<void>
}

export function useAppBootstrap(options: BootstrapOptions) {
  const timeoutMs = options.timeoutMs ?? APP_BOOTSTRAP_TIMEOUT_MS
  const phase = ref<BootstrapPhase>('idle')
  const elapsedSeconds = ref(0)
  const errorMessage = ref('')
  const attempt = ref(0)

  let controller: AbortController | null = null
  let elapsedTimer: ReturnType<typeof setInterval> | null = null
  let timeoutTimer: ReturnType<typeof setTimeout> | null = null

  function clearTimers(): void {
    if (elapsedTimer !== null) {
      clearInterval(elapsedTimer)
      elapsedTimer = null
    }
    if (timeoutTimer !== null) {
      clearTimeout(timeoutTimer)
      timeoutTimer = null
    }
  }

  function abortCurrent(): void {
    if (!controller) return
    controller.abort()
    controller = null
  }

  function cancel(): void {
    clearTimers()
    abortCurrent()
  }

  function start(): void {
    clearTimers()
    abortCurrent()

    const currentController = new AbortController()
    controller = currentController
    attempt.value += 1
    phase.value = 'loading'
    elapsedSeconds.value = 0
    errorMessage.value = ''
    const startedAt = Date.now()

    elapsedTimer = setInterval(() => {
      if (controller !== currentController) return
      elapsedSeconds.value = Math.floor((Date.now() - startedAt) / 1000)
    }, 500)

    timeoutTimer = setTimeout(() => {
      if (controller !== currentController || phase.value !== 'loading') return
      phase.value = 'timed_out'
      errorMessage.value = `初始化耗时已超过 ${Math.round(timeoutMs / 1000)} 秒，可能是网关响应慢或鉴权服务挂起。`
      // 超时只切换 UI 提示，不中止请求；用户可继续等待或点击重试再 abort
    }, timeoutMs)

    const { signal } = currentController
    let loaderPromise: Promise<void>
    try {
      loaderPromise = Promise.resolve(options.loader(signal))
    } catch (error) {
      loaderPromise = Promise.reject(error)
    }

    void loaderPromise.then(
      () => {
        if (controller !== currentController || signal.aborted) return
        clearTimers()
        phase.value = 'ready'
        errorMessage.value = ''
      },
      (error: unknown) => {
        if (controller !== currentController || signal.aborted) return
        clearTimers()
        phase.value = 'failed'
        errorMessage.value = error instanceof Error && error.message.trim()
          ? error.message
          : '初始化失败，请检查网络或稍后重试。'
      }
    )
  }

  function retry(): void {
    start()
  }

  if (getCurrentInstance()) {
    onBeforeUnmount(cancel)
  }

  return { phase, elapsedSeconds, errorMessage, attempt, start, retry, cancel }
}
