/**
 * BzDialog · 弹层栈（模块级单例，跨实例共享）
 * ---------------------------------------------------------------------
 * 职责（单一事实来源）：
 *  1. 顺序：stack 末尾即栈顶；order 单调递增不复用，z-index 由组件按
 *     calc(var(--bz-comp-overlay-z) + var(--bz-comp-overlay-z-step) * order) 计算；
 *  2. ESC 归属：只在栈顶响应；非栈顶放行；栈顶 closeOnEsc=false 时吞掉事件但不关闭；
 *     输入法合成态（isComposing / keyCode 229）不处理；
 *  3. 全局监听惰性挂载（捕获阶段）：keydown（ESC + Tab 循环）与 focusin（焦点逃逸拉回），
 *     栈空即卸载；
 *  4. 焦点恢复：出栈时同步恢复打开前保存的触发点（isConnected / 非 disabled /
 *     非 inert / 非 aria-hidden / 非 body），失败忽略；
 *  5. 滚动锁与背景 inert 随栈顶变化同步。
 */

import { scrollLock } from './scroll-lock.ts'
import { clearDialogRoots, restoreAllInert, syncInert } from './inert-guard.ts'
import {
  getFocusableElements,
  handleFocusTrapKeyDown,
} from './focus-trap.ts'

export type BzOverlayCloseReason = 'escape'

interface BzOverlayEntry {
  id: number
  order: number
  closeOnEsc: boolean
  onRequestClose: ((reason: BzOverlayCloseReason) => void) | null
  restoreTarget: HTMLElement | null
  panel: HTMLElement | null
}

export interface BzOverlayRegisterOptions {
  closeOnEsc?: boolean
  onRequestClose?: (reason: BzOverlayCloseReason) => void
  restoreTarget?: HTMLElement | null
  panel?: HTMLElement | null
}

const stack: BzOverlayEntry[] = []
let seq = 0
let nextOrder = 0
let listenerAttached = false

/** 模块级唯一数值 ID（栈与观测属性使用） */
export function nextBzDialogId(): number {
  seq += 1
  return seq
}

function captureRestoreTarget(): HTMLElement | null {
  if (typeof document === 'undefined') return null
  const active = document.activeElement
  return active instanceof HTMLElement ? active : null
}

/** 入栈（已存在则移除后重新压到栈顶），返回当前深度下标 */
export function pushBzDialog(id: number, options: BzOverlayRegisterOptions = {}): number {
  const index = stack.findIndex((item) => item.id === id)
  if (index >= 0) stack.splice(index, 1)

  const prevSize = stack.length
  stack.push({
    id,
    order: nextOrder,
    closeOnEsc: options.closeOnEsc ?? true,
    onRequestClose: options.onRequestClose ?? null,
    restoreTarget:
      options.restoreTarget !== undefined ? options.restoreTarget : captureRestoreTarget(),
    panel: options.panel ?? null,
  })
  nextOrder += 1
  syncGlobalListener()
  syncScrollLock(prevSize, stack.length)
  syncInertForTop()
  return stack.length - 1
}

/** 出栈（默认同步恢复焦点；卸载路径传 restoreFocus:false） */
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

export function updateBzDialogEscapePolicy(id: number, closeOnEsc: boolean): void {
  const entry = stack.find((item) => item.id === id)
  if (entry) entry.closeOnEsc = closeOnEsc
}

export function updateBzDialogPanel(id: number, panel: HTMLElement | null): void {
  const entry = stack.find((item) => item.id === id)
  if (entry) entry.panel = panel
}

export function isTopBzDialog(id: number): boolean {
  return stack.length > 0 && stack[stack.length - 1].id === id
}

export function getBzDialogDepth(id: number): number {
  const index = stack.findIndex((item) => item.id === id)
  return index < 0 ? 0 : index
}

export function getBzDialogOrder(id: number): number {
  const entry = stack.find((item) => item.id === id)
  return entry ? entry.order : 0
}

export function getBzDialogStackSize(): number {
  return stack.length
}

/** 测试/异常恢复：清空栈、卸载监听、还原滚动锁与 inert */
export function resetBzDialogStack(): void {
  stack.length = 0
  nextOrder = 0
  syncGlobalListener()
  scrollLock.reset()
  restoreAllInert()
  clearDialogRoots()
  syncInertForTop()
}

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
    document.addEventListener('focusin', handleGlobalFocusin, true)
    listenerAttached = true
  } else if (stack.length === 0 && listenerAttached) {
    document.removeEventListener('keydown', handleGlobalKeydown, true)
    document.removeEventListener('focusin', handleGlobalFocusin, true)
    listenerAttached = false
  }
}

function handleGlobalKeydown(event: KeyboardEvent): void {
  const top = stack[stack.length - 1]
  if (!top) return

  if (event.key === 'Escape') {
    if (event.isComposing || event.keyCode === 229) return
    event.preventDefault()
    event.stopPropagation()
    if (!top.closeOnEsc) return
    top.onRequestClose?.('escape')
    return
  }

  if (event.key === 'Tab') {
    handleFocusTrapKeyDown(event, top.panel, () => true)
  }
}

function handleGlobalFocusin(event: FocusEvent): void {
  const top = stack[stack.length - 1]
  if (!top || !top.panel || !top.panel.isConnected) return
  const panel = top.panel
  const target = event.target as Node | null
  if (target && panel.contains(target)) return

  const focusables = getFocusableElements(panel)
  const next = focusables[0] ?? panel
  if (next === panel && !panel.hasAttribute('tabindex')) panel.setAttribute('tabindex', '-1')
  if (document.activeElement !== next && next.isConnected) {
    next.focus({ preventScroll: true })
  }
}

function restoreFocus(target: HTMLElement | null): void {
  if (!target || typeof document === 'undefined') return
  if (!target.isConnected) return
  if (target === document.body) return
  if (target.hasAttribute('disabled') || (target as HTMLButtonElement).disabled) return
  if (target.hasAttribute('hidden')) return
  if (typeof target.closest === 'function') {
    if (target.closest('[inert]')) return
    const hidden = target.closest('[aria-hidden="true"]')
    if (hidden && hidden !== target.ownerDocument?.body) return
  }
  if (typeof target.focus === 'function') target.focus({ preventScroll: true })
}
