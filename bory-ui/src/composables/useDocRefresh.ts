import { ElMessageBox } from 'element-plus'
import { onActivated, onBeforeUnmount, watch } from 'vue'
import useTagsViewStore, { type DocInvalidationEvent } from '@/store/modules/tagsView'

type DocFetch = (signal: AbortSignal) => Promise<void>

interface UseDocRefreshOptions {
  isDirty?: () => boolean
  confirmOverwrite?: () => Promise<boolean>
  confirmConflict?: (event: DocInvalidationEvent) => Promise<boolean>
}

const ACTION_LABELS: Record<DocInvalidationEvent['action'], string> = {
  SAVE: '保存',
  SUBMIT: '提交',
  APPROVE: '审核',
  POST: '过账',
  REVERSE: '红冲',
  CANCEL: '作废'
}

function isAbortLike(error: any, signal?: AbortSignal): boolean {
  if (signal?.aborted) return true
  return error?.code === 'ERR_CANCELED' || error?.name === 'CanceledError' || error?.name === 'AbortError'
}

export function useDocRefresh(
  tabKey: string,
  docKey: string,
  fetchFn: DocFetch,
  options: UseDocRefreshOptions = {}
) {
  const tagsViewStore = useTagsViewStore()
  let controller: AbortController | null = null
  let runSeq = 0

  async function confirmOverwrite(): Promise<boolean> {
    if (options.confirmOverwrite) return options.confirmOverwrite()
    try {
      await ElMessageBox.confirm(
        '服务端单据已更新（如已审核），是否覆盖本地草稿？',
        '单据已更新',
        {
          type: 'warning',
          confirmButtonText: '覆盖本地草稿',
          cancelButtonText: '保留本地草稿'
        }
      )
      return true
    } catch {
      return false
    }
  }

  async function confirmConflict(event: DocInvalidationEvent): Promise<boolean> {
    if (options.confirmConflict) return options.confirmConflict(event)
    const actionLabel = ACTION_LABELS[event.action] ?? event.action
    const reversalText = event.action === 'REVERSE' && event.reversalDocNo
      ? `（关联单据：${event.reversalDocNo}）`
      : ''
    try {
      await ElMessageBox.confirm(
        `来源单据 ${event.sourceDocKey} 已执行${actionLabel}操作${reversalText}，当前页签存在未保存修改，是否放弃本地草稿并加载最新数据？`,
        '数据冲突提示',
        {
          type: 'warning',
          confirmButtonText: '放弃草稿并刷新',
          cancelButtonText: '保留本地草稿'
        }
      )
      return true
    } catch {
      return false
    }
  }

  async function run(source: 'manual' | 'invalidate' | 'conflict', conflictEvent?: DocInvalidationEvent): Promise<void> {
    if (source === 'invalidate') {
      const dirty = options.isDirty ? options.isDirty() : tagsViewStore.isViewDirty(tabKey)
      if (dirty && !(await confirmOverwrite())) return
    }
    if (source === 'conflict' && conflictEvent) {
      const dirty = options.isDirty ? options.isDirty() : tagsViewStore.isViewDirty(tabKey)
      if (dirty && !(await confirmConflict(conflictEvent))) return
    }
    controller?.abort()
    const currentController = new AbortController()
    controller = currentController
    const seq = ++runSeq
    try {
      await fetchFn(currentController.signal)
    } catch (error: any) {
      if (isAbortLike(error, currentController.signal) || seq !== runSeq) return
      throw error
    }
  }

  function trigger(source: 'manual' | 'invalidate' | 'conflict', conflictEvent?: DocInvalidationEvent): void {
    void run(source, conflictEvent).catch(() => {})
  }

  const unsubscribe = tagsViewStore.registerRefreshSubscriber(tabKey)

  watch(
    () => tagsViewStore.refreshTokens[tabKey],
    (token: number | undefined, previous: number | undefined) => {
      if (token && token !== previous) trigger('manual')
    }
  )

  onActivated(() => {
    const conflictEvent = tagsViewStore.consumeConflict(docKey)
    if (conflictEvent) {
      tagsViewStore.consumeInvalidated(docKey)
      trigger('conflict', conflictEvent)
      return
    }
    if (tagsViewStore.consumeInvalidated(docKey)) trigger('invalidate')
  })

  onBeforeUnmount(() => {
    unsubscribe()
    controller?.abort()
    controller = null
  })

  return {
    refresh: () => run('manual'),
    abort: () => {
      controller?.abort()
      controller = null
    }
  }
}
