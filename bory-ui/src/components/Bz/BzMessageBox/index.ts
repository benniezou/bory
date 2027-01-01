/**
 * BzMessageBox · 命令式工厂（BZ-COMP/message）
 * ---------------------------------------------------------------------------
 * index.ts 承载「模态框服务」本体（跨实例栈管理与 Promise 结算是模块级状态）。
 * 结算语义由调用模式决定（门面契约测试锁定，两套语义互不顶替）：
 *  - 'boolean'（门面 messageBox）：确认 → resolve(true)；一切取消 → resolve(false)；
 *  - 'reject' （门面 confirm / prompt）：确认 → resolve(true | {value})；
 *    取消（按钮/关闭键/遮罩/Esc/程序化）→ reject(Error('cancel:<reason>'))。
 * 栈基础设施全部复用 BzDialog（dialog-stack / inert-guard / focus-trap），
 * 关闭键落定即同步 pop（滚动锁释放、焦点恢复），退场动画走 LEAVE_MS 兜底后卸载。
 */
import { createVNode, render } from 'vue'
import BzMessageBox from './BzMessageBox.vue'
import {
  getBzDialogOrder,
  getBzDialogStackSize,
  nextBzDialogId,
  popBzDialog,
  pushBzDialog,
} from '../BzDialog/dialog-stack.ts'
import { registerDialogRoot, unregisterDialogRoot } from '../BzDialog/inert-guard.ts'
import { focusFirstInContainer } from '../BzDialog/focus-trap.ts'
import type {
  BzMessageBoxDismissReason,
  BzMessageBoxOptions,
  BzMessageBoxPromptOptions,
  BzMessageBoxType,
  BzMessageBoxVariant,
} from './BzMessageBox.types.ts'

export { default as BzMessageBox } from './BzMessageBox.vue'
export type {
  BzMessageBoxProps,
  BzMessageBoxEmits,
  BzMessageBoxConfirmPayload,
  BzMessageBoxDismissReason,
  BzMessageBoxVariant,
  BzMessageBoxType,
  BzMessageBoxOptions,
  BzMessageBoxPromptOptions,
} from './BzMessageBox.types.ts'

/** prompt 结果（对齐既有 30 处 prompt 用法的 value 回传） */
export interface BzMessageBoxPromptResult {
  value: string
}

const LEAVE_MS = 240

type SettleMode = 'boolean' | 'reject' | 'prompt'

interface BoxState {
  dialogId: number
  order: number
  title: string
  message: string
  variant: BzMessageBoxVariant
  type?: BzMessageBoxType
  confirmText: string
  cancelText: string
  showClose: boolean
  closeOnMask: boolean
  closeOnEsc: boolean
  dangerouslyUseHTMLString: boolean
  inputPlaceholder?: string
  inputValue: string
  inputType: 'text' | 'textarea'
  inputPattern?: RegExp
  inputErrorMessage?: string
  inputValidator?: (value: string) => boolean | string
  closing: boolean
}

interface BoxEntry {
  id: number
  mode: SettleMode
  state: BoxState
  wrapper: HTMLDivElement
  settled: boolean
  timer: ReturnType<typeof setTimeout> | null
  resolve: ((value: unknown) => void) | null
  reject: ((reason: unknown) => void) | null
}

const entries: BoxEntry[] = []

function paint(entry: BoxEntry): void {
  render(
    createVNode(BzMessageBox, {
      ...entry.state,
      onConfirm: (payload: { value?: string }) => settleConfirm(entry, payload),
      onDismiss: (reason: BzMessageBoxDismissReason) => settleDismiss(entry, reason),
    }),
    entry.wrapper,
  )
}

function destroy(entry: BoxEntry): void {
  const idx = entries.indexOf(entry)
  if (idx >= 0) entries.splice(idx, 1)
  if (entry.timer !== null) {
    clearTimeout(entry.timer)
    entry.timer = null
  }
  render(null, entry.wrapper)
  entry.wrapper.remove()
  unregisterDialogRoot(entry.id)
}

function beginClose(entry: BoxEntry): void {
  // 结算即出栈：滚动锁/inert 释放与焦点恢复不等动画（与 BzDialog 关闭同口径）
  popBzDialog(entry.id, { restoreFocus: true })
  entry.state.closing = true
  paint(entry)
  entry.timer = setTimeout(() => destroy(entry), LEAVE_MS)
}

function settleConfirm(entry: BoxEntry, payload: { value?: string }): void {
  if (entry.settled) return
  entry.settled = true
  if (entry.mode === 'prompt') entry.resolve?.({ value: payload.value ?? '' })
  else entry.resolve?.(true)
  beginClose(entry)
}

function settleDismiss(entry: BoxEntry, reason: BzMessageBoxDismissReason): void {
  if (entry.settled) return
  entry.settled = true
  if (entry.mode === 'boolean') entry.resolve?.(false)
  else entry.reject?.(new Error(`cancel:${reason}`))
  beginClose(entry)
}

function openRaw(options: BzMessageBoxPromptOptions, mode: SettleMode): Promise<unknown> {
  const id = nextBzDialogId()
  const entry: BoxEntry = {
    id,
    mode,
    wrapper: document.createElement('div'),
    settled: false,
    timer: null,
    resolve: null,
    reject: null,
    state: {
      dialogId: id,
      order: getBzDialogStackSize(),
      title: options.title,
      message: options.message,
      variant: mode === 'prompt' ? 'prompt' : 'confirm',
      type: options.type,
      confirmText: options.confirmText ?? '确定',
      cancelText: options.cancelText ?? '取消',
      showClose: options.showClose ?? true,
      closeOnMask: options.closeOnMask ?? true,
      closeOnEsc: options.closeOnEsc ?? true,
      dangerouslyUseHTMLString: options.dangerouslyUseHTMLString ?? false,
      inputPlaceholder: options.inputPlaceholder,
      inputValue: options.inputValue ?? '',
      inputType: options.inputType ?? 'text',
      inputPattern: options.inputPattern,
      inputErrorMessage: options.inputErrorMessage,
      inputValidator: options.inputValidator,
      closing: false,
    },
  }
  entries.push(entry)
  document.body.appendChild(entry.wrapper)
  paint(entry)

  const layer = entry.wrapper.querySelector('.bz-message-box-layer') as HTMLElement | null
  const panel = entry.wrapper.querySelector('.bz-message-box') as HTMLElement | null
  if (layer && panel) {
    registerDialogRoot(id, layer)
    pushBzDialog(id, {
      closeOnEsc: entry.state.closeOnEsc,
      onRequestClose: () => settleDismiss(entry, 'escape'),
      restoreTarget: document.activeElement instanceof HTMLElement ? document.activeElement : null,
      panel,
    })
    entry.state.order = getBzDialogOrder(id)
    paint(entry)
    focusFirstInContainer(panel)
  }

  return new Promise((resolve, reject) => {
    entry.resolve = resolve
    entry.reject = reject
  })
}

/** 确认框 · messageBox 语义：取消 → resolve(false) */
export function openBzMessageBox(options: BzMessageBoxOptions): Promise<boolean> {
  return openRaw(options, 'boolean') as Promise<boolean>
}

/** 确认框 · confirm 语义（EP 兼容）：取消 → reject */
export function openBzConfirm(options: BzMessageBoxOptions): Promise<boolean> {
  return openRaw(options, 'reject') as Promise<boolean>
}

/** 输入框：确认 → resolve({value})；取消 → reject */
export function openBzPrompt(options: BzMessageBoxPromptOptions): Promise<BzMessageBoxPromptResult> {
  return openRaw(options, 'prompt') as Promise<BzMessageBoxPromptResult>
}

/** 关闭全部在屏确认框（boolean 语义 resolve(false)，reject 语义 reject） */
export function closeAllBzMessageBoxes(): void {
  for (const entry of [...entries]) settleDismiss(entry, 'programmatic')
}

/** 当前未结算确认框数 */
export function getBzMessageBoxCount(): number {
  return entries.filter((entry) => !entry.settled).length
}

/** 测试隔离：立即结算未关闭实例并卸载全部 DOM（不恢复焦点） */
export function resetBzMessageBoxes(): void {
  for (const entry of [...entries]) {
    if (!entry.settled) {
      entry.settled = true
      if (entry.mode === 'boolean') entry.resolve?.(false)
      else entry.reject?.(new Error('cancel:programmatic'))
    }
    popBzDialog(entry.id, { restoreFocus: false })
    destroy(entry)
  }
}
