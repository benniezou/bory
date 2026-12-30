/**
 * BzDialog · 弹层栈（模块级单例，跨实例共享）
 * ---------------------------------------------------------------------
 * 职责（单一事实来源）：
 *  1. 顺序：stack 末尾即栈顶；`order` 单调递增、不复用，z-index 用
 *     calc(var(--bz-comp-overlay-z) + var(--bz-comp-overlay-z-step) * order) 逐层抬高。
 *     —— 用单调 order 而不是「数组下标」：关闭中间层后下标会重排，新弹层若复用下标
 *     可能与仍在显示的层撞 z-index。
 *  2. ESC 归属：只在栈顶响应；非栈顶一律放行（让下层宿主快捷键正常工作）；
 *     栈顶 closeOnEsc=false 时**吞掉**事件但不关闭（避免 Esc 穿透去触发背景快捷键）。
 *  3. 全局监听惰性挂载：栈为空不挂 keydown；首层入栈挂载、末层出栈卸载，常驻开销为零。
 *     监听在捕获阶段（true），先于面板内任何 target/bubble 监听，避免被表格/编辑器吃掉。
 *  4. 焦点恢复集中在这里：入栈时记录触发点，出栈时校验 isConnected / disabled /
 *     inert / aria-hidden 后再恢复，并在微任务里执行 + preventScroll 消抖。
 *
 * 同时提供模块级自增 ID：`<script setup>` 内声明的计数器是每实例的，
 * 会导致多个 Dialog 的 titleId 撞车（aria-labelledby 指向同一 id），
 * 因此 ID 必须来自模块作用域。
 */

import { scrollLock } from './scroll-lock.ts'
import { clearDialogRoots, restoreAllInert, syncInert } from './inert-guard.ts'

export type BzOverlayCloseReason = 'escape'

interface BzOverlayEntry {
  id: number
  /** 单调递增的层级序号（不因中间层关闭而重排） */
  order: number
  closeOnEsc: boolean
  onRequestClose: ((reason: BzOverlayCloseReason) => void) | null
  restoreTarget: HTMLElement | null
}

export interface BzOverlayRegisterOptions {
  /** ESC 是否允许关闭本层（默认 true）；false 时 Esc 被吞掉但不关闭 */
  closeOnEsc?: boolean
  /** 栈顶收到 ESC 时回调 */
  onRequestClose?: (reason: BzOverlayCloseReason) => void
  /** 覆盖默认的「当前 activeElement」作为焦点恢复目标 */
  restoreTarget?: HTMLElement | null
}

const stack: BzOverlayEntry[] = []
let seq = 0
let nextOrder = 0
let listenerAttached = false

/** 模块级唯一 ID（aria-labelledby 等需全局唯一） */
export function nextBzDialogId(): number {
  seq += 1
  return seq
}

/**
 * 记录触发点。
 * 注意：不能因为「触发点在某个弹层内」就跳过——嵌套弹层关闭后焦点必须回到下层弹层里的
 * 那个按钮（这是既有契约）。若该弹层已被移除，出栈时的 isConnected 校验会自然放弃恢复。
 */
function captureRestoreTarget(): HTMLElement | null {
  if (typeof document === 'undefined') return null
  const active = document.activeElement as HTMLElement | null
  if (!active || active === document.body) return null
  return active
}

/** 入栈（已存在则提升到栈顶），返回当前深度下标（0 = 最底层，用于 data-bz-dialog-depth） */
export function pushBzDialog(id: number, options: BzOverlayRegisterOptions = {}): number {
  const index = stack.findIndex((item) => item.id === id)
  if (index >= 0) stack.splice(index, 1)

  const prevSize = stack.length
  stack.push({
    id,
    order: nextOrder,
    closeOnEsc: options.closeOnEsc ?? true,
    onRequestClose: options.onRequestClose ?? null,
    restoreTarget: options.restoreTarget !== undefined ? options.restoreTarget : captureRestoreTarget(),
  })
  nextOrder += 1
  syncGlobalListener()
  syncScrollLock(prevSize, stack.length)
  syncInertForTop()
  return stack.length - 1
}

/** 出栈（默认恢复焦点；组件卸载时应传 restoreFocus:false 以避免销毁期抖动） */
export function popBzDialog(id: number, options: { restoreFocus?: boolean } = {}): void {
  const index = stack.findIndex((item) => item.id === id)
  if (index === -1) return

  const prevSize = stack.length
  const [removed] = stack.splice(index, 1)
  if (stack.length === 0) nextOrder = 0
  syncGlobalListener()
  syncScrollLock(prevSize, stack.length)
  syncInertForTop()

  if (options.restoreFocus !== false) restoreFocus(removed.restoreTarget)
}

/** 更新某一层的 ESC 策略（prop 变化时由组件同步） */
export function updateBzDialogEscapePolicy(id: number, closeOnEsc: boolean): void {
  const entry = stack.find((item) => item.id === id)
  if (entry) entry.closeOnEsc = closeOnEsc
}

/** 是否栈顶（只有栈顶弹层响应 ESC） */
export function isTopBzDialog(id: number): boolean {
  return stack.length > 0 && stack[stack.length - 1].id === id
}

/** 当前深度下标（未入栈时为 0） */
export function getBzDialogDepth(id: number): number {
  const index = stack.findIndex((item) => item.id === id)
  return index < 0 ? 0 : index
}

/** 层级序号（z-index 计算用；未入栈时为 0） */
export function getBzDialogOrder(id: number): number {
  const entry = stack.find((item) => item.id === id)
  return entry ? entry.order : 0
}

/** 当前栈深度（用于测试断言与诊断） */
export function getBzDialogStackSize(): number {
  return stack.length
}

/** 测试专用：清空栈、卸载监听并解除滚动锁定（避免用例互相污染） */
export function resetBzDialogStack(): void {
  stack.length = 0
  nextOrder = 0
  syncGlobalListener()
  scrollLock.reset()
  restoreAllInert()
  clearDialogRoots()
  syncInertForTop()
}

/**
 * 引用计数联动：首层入栈加锁、末层出栈解锁。
 * 中间层开关只改计数，不会让背景在仍有弹层时被放出来。
 */
function syncScrollLock(prevSize: number, nextSize: number): void {
  if (prevSize === 0 && nextSize > 0) scrollLock.lock()
  else if (prevSize > 0 && nextSize === 0) scrollLock.unlock()
}

function syncInertForTop(): void {
  const top = stack.length ? stack[stack.length - 1] : null
  syncInert(top ? top.id : null)
}

function syncGlobalListener(): void {
  if (typeof document === 'undefined') return
  if (stack.length > 0 && !listenerAttached) {
    document.addEventListener('keydown', handleGlobalKeydown, true)
    listenerAttached = true
  } else if (stack.length === 0 && listenerAttached) {
    document.removeEventListener('keydown', handleGlobalKeydown, true)
    listenerAttached = false
  }
}

function handleGlobalKeydown(event: KeyboardEvent): void {
  if (event.key !== 'Escape') return
  // 输入法合成态：中文/日文输入法用 Esc 取消选词，不得误关弹层
  if (event.isComposing) return

  const top = stack[stack.length - 1]
  if (!top) return

  // 捕获阶段就拦下：背景快捷键（表格/编辑器）拿不到这次 Esc
  event.preventDefault()
  event.stopPropagation()

  // 栈顶明确不允许 Esc 关闭：吞掉事件但不关闭，也不下穿到下层弹层
  if (!top.closeOnEsc) return

  top.onRequestClose?.('escape')
}

/** 焦点恢复：目标必须仍然可用，否则放弃（不回退到 body，避免抢焦点） */
function restoreFocus(target: HTMLElement | null): void {
  if (!target) return
  queueMicrotask(() => {
    if (!target.isConnected) return
    if ((target as HTMLButtonElement).disabled) return
    if (typeof target.closest === 'function') {
      if (target.closest('[inert]')) return
      const hidden = target.closest('[aria-hidden="true"]')
      if (hidden && hidden !== target.ownerDocument?.body) return
    }
    if (typeof target.focus === 'function') target.focus({ preventScroll: true })
  })
}
