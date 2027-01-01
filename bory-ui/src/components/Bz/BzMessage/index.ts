/**
 * BzMessage · 命令式工厂（BZ-COMP/message）
 * ---------------------------------------------------------------------------
 * 本目录 index.ts 不是薄再导出，而是「轻提示服务」本体，理由：
 *  1. BzMessage.vue 是纯展示件（渲染态 props），时长计时 / 队列堆叠 / 退场落定
 *     是跨实例的模块级状态，放进组件反而制造「每个 toast 自管计时器」的泄漏面；
 *  2. 工厂与组件同目录，保证「组件即服务」的单一入口（对齐 EP 使用心智）。
 *
 * 生命周期约定：
 *  - 容器 `.bz-message-list` 随第一条消息创建；最后一条退场后立即从 body 移除；
 *  - 每条消息的 duration 计时器在 close（手动或超时）时 clearTimeout，无悬挂定时器；
 *  - 退场动画落定采用固定 LEAVE_MS 兜底（同 BzDialog LEAVE_FALLBACK_MS 先例），
 *    不依赖 transitionend，jsdom / 降级动效下行为一致。
 */
import { createVNode, render } from 'vue'
import BzMessage from './BzMessage.vue'
import type { BzMessageHandle, BzMessageOptions, BzMessageType } from './BzMessage.types.ts'

export { default as BzMessage } from './BzMessage.vue'
export type {
  BzMessageProps,
  BzMessageType,
  BzMessageOptions,
  BzMessageHandle,
} from './BzMessage.types.ts'

/** 缺省自动关闭时长（ms）；0 由调用方显式声明为常驻 */
export const BZ_MESSAGE_DEFAULT_DURATION = 3000
/** 退场动画落定兜底（ms），与样式 transition duration-fast/base 同量级 */
const LEAVE_MS = 240

interface MessageItem {
  state: { message: string; type: BzMessageType; closing: boolean }
  wrapper: HTMLDivElement
  timer: ReturnType<typeof setTimeout> | null
  settled: boolean
}

let container: HTMLDivElement | null = null
let items: MessageItem[] = []

function ensureContainer(): HTMLDivElement {
  if (container && container.isConnected) return container
  const el = document.createElement('div')
  el.className = 'bz-message-list'
  document.body.appendChild(el)
  container = el
  return el
}

function paint(item: MessageItem): void {
  render(createVNode(BzMessage, { ...item.state }), item.wrapper)
}

function destroy(item: MessageItem): void {
  const idx = items.indexOf(item)
  if (idx >= 0) items.splice(idx, 1)
  render(null, item.wrapper)
  item.wrapper.remove()
  if (items.length === 0 && container) {
    container.remove()
    container = null
  }
}

function startLeave(item: MessageItem): void {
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

/**
 * 打开一条轻提示。字符串入参按 info 处理（与门面契约一致）。
 * 返回句柄仅暴露 close：重复 close / 超时后 close 均无副作用。
 */
export function showBzMessage(options: BzMessageOptions | string): BzMessageHandle {
  const normalized: BzMessageOptions = typeof options === 'string' ? { message: options } : options
  const item: MessageItem = {
    state: {
      message: normalized.message,
      type: normalized.type ?? 'info',
      closing: false,
    },
    wrapper: document.createElement('div'),
    timer: null,
    settled: false,
  }
  items.push(item)
  ensureContainer().appendChild(item.wrapper)
  paint(item)

  const duration = normalized.duration ?? BZ_MESSAGE_DEFAULT_DURATION
  if (duration > 0) {
    item.timer = setTimeout(() => startLeave(item), duration)
  }
  return { close: () => startLeave(item) }
}

/** 关闭全部在屏消息（走退场动画；对应门面可选能力 closeAll） */
export function closeAllBzMessages(): void {
  for (const item of [...items]) startLeave(item)
}

/** 当前在屏消息数（含退场中） */
export function getBzMessageCount(): number {
  return items.length
}

/** 测试隔离：立即卸载全部消息与容器，不触发动画落定 */
export function resetBzMessages(): void {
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
