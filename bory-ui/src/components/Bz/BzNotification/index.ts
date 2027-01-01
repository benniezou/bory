/**
 * BzNotification · 命令式工厂（BZ-COMP/message）
 * ---------------------------------------------------------------------------
 * index.ts 承载「通知服务」本体（理由同 BzMessage：跨实例队列与计时器属模块级状态）。
 * 关键契约：
 *  - 弹出/关闭均不主动移动焦点（不打断用户输入），× 键为原生 button，键盘可达且焦点可见；
 *  - 容器随首条创建、末条退场后移除；duration 计时在 close 时 clearTimeout；
 *  - 组件上抛 'close' → 工厂统一走退场落定（手动与超时同一条路径）。
 */
import { createVNode, render } from 'vue'
import BzNotification from './BzNotification.vue'
import type { BzNotificationHandle, BzNotificationOptions, BzNotificationType } from './BzNotification.types.ts'

export { default as BzNotification } from './BzNotification.vue'
export type {
  BzNotificationProps,
  BzNotificationEmits,
  BzNotificationType,
  BzNotificationOptions,
  BzNotificationHandle,
} from './BzNotification.types.ts'

/** 缺省自动关闭时长（ms）；0 显式声明常驻 */
export const BZ_NOTIFICATION_DEFAULT_DURATION = 4500
const LEAVE_MS = 240

interface NotificationItem {
  state: { message: string; title?: string; type: BzNotificationType; closing: boolean }
  wrapper: HTMLDivElement
  timer: ReturnType<typeof setTimeout> | null
  settled: boolean
}

let container: HTMLDivElement | null = null
let items: NotificationItem[] = []

function ensureContainer(): HTMLDivElement {
  if (container && container.isConnected) return container
  const el = document.createElement('div')
  el.className = 'bz-notification-list'
  document.body.appendChild(el)
  container = el
  return el
}

function paint(item: NotificationItem): void {
  render(
    createVNode(BzNotification, {
      ...item.state,
      onClose: () => startLeave(item),
    }),
    item.wrapper,
  )
}

function destroy(item: NotificationItem): void {
  const idx = items.indexOf(item)
  if (idx >= 0) items.splice(idx, 1)
  render(null, item.wrapper)
  item.wrapper.remove()
  if (items.length === 0 && container) {
    container.remove()
    container = null
  }
}

function startLeave(item: NotificationItem): void {
  if (item.settled) return
  item.settled = true
  if (item.timer !== null) {
    clearTimeout(item.timer)
    item.timer = null
  }
  item.state.closing = true
  paint(item)
  item.timer = setTimeout(() => {
    item.timer = null
    destroy(item)
  }, LEAVE_MS)
}

/** 打开一条通知；返回句柄仅暴露 close（重复调用无副作用） */
export function showBzNotification(options: BzNotificationOptions): BzNotificationHandle {
  const item: NotificationItem = {
    state: {
      message: options.message,
      title: options.title,
      type: options.type ?? 'info',
      closing: false,
    },
    wrapper: document.createElement('div'),
    timer: null,
    settled: false,
  }
  items.push(item)
  ensureContainer().appendChild(item.wrapper)
  paint(item)

  const duration = options.duration ?? BZ_NOTIFICATION_DEFAULT_DURATION
  if (duration > 0) {
    item.timer = setTimeout(() => startLeave(item), duration)
  }
  return { close: () => startLeave(item) }
}

/** 当前在屏通知数（含退场中） */
export function getBzNotificationCount(): number {
  return items.length
}

/** 测试隔离：立即卸载全部通知与容器 */
export function resetBzNotifications(): void {
  for (const item of items) {
    if (item.timer !== null) clearTimeout(item.timer)
    item.timer = null
    render(null, item.wrapper)
    item.wrapper.remove()
  }
  items = []
  if (container) {
    container.remove()
    container = null
  }
}
