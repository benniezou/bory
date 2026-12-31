/**
 * BZ 服务门面的消费端（EP-10-05A-07 接线的最小单元）。
 *
 * 设计约束（与 `design-system/services/bz-service.ts` 契约一致）：
 * 1. 不新建第二套 Loading 状态体系——只消费既有 `loading()` 契约；
 * 2. `setText` 是可选能力，底层拿不到实例时不许「关闭再打开」伪造（契约注释已写明）；
 * 3. 遮罩在底层是全局单实例（`$modal.loading` 只保存一个 instance），
 *    因此引用计数放在**模块级**：两个组件同时 start 不会叠出第二层遮罩。
 */
import { computed, getCurrentScope, onScopeDispose, ref, type ComputedRef } from 'vue'

import {
  confirm,
  loading as openMask,
  message,
  messageBox,
  notify,
} from '@/design-system/services/bz-service'

/** 模块级：当前未关闭的持有者总数 */
const holders = ref(0)

/** 模块级：当前打开的遮罩句柄（null 表示未打开） */
let handle: { close: () => void } | null = null

/** 供未来业务代码从单一入口取服务，避免各自 import 底层实现 */
export function useBzService() {
  return { message, notify, messageBox, confirm, loading: openMask }
}

export interface UseLoadingReturn {
  /** 本实例是否持有遮罩（引用计数 > 0） */
  readonly active: ComputedRef<boolean>
  start(text?: string): void
  stop(): void
}

/**
 * 引用计数的遮罩句柄。
 *
 * - `start()` 幂等叠加：重复调用只加计数，不再开第二层；
 * - `stop()` 幂等：多余的 stop 是空操作，不会关掉别人持有的遮罩；
 * - 作用域销毁（组件卸载 / effectScope.stop）自动释放本实例持有的全部层级；
 * - `openMask()` 抛错（门面未注册）时**不增加计数**，避免永久残留 active。
 */
export function useLoading(): UseLoadingReturn {
  const mine = ref(0)

  function start(text?: string): void {
    if (holders.value === 0) {
      // 先打开再计数：打开抛错时不留下脏计数
      handle = openMask(text)
    }
    holders.value += 1
    mine.value += 1
  }

  function stop(): void {
    if (mine.value === 0) return
    mine.value -= 1
    holders.value -= 1
    if (holders.value === 0 && handle) {
      handle.close()
      handle = null
    }
  }

  if (getCurrentScope()) {
    onScopeDispose(() => {
      while (mine.value > 0) stop()
    })
  }

  return {
    active: computed(() => mine.value > 0),
    start,
    stop,
  }
}

/** 仅供测试复位模块级状态；业务代码不得调用 */
export function resetBzLoadingForTests(): void {
  if (handle) handle.close()
  handle = null
  holders.value = 0
}
