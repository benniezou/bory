/**
 * BzLoading · 命令式工厂（BZ-COMP/message）
 * ---------------------------------------------------------------------------
 * index.ts 承载「遮罩服务」本体（跨实例栈管理为模块级状态）。
 * 关键契约：
 *  - 每次 openBzLoading 独立实例，close 幂等；
 *  - 复用 BzDialog 的 dialog-stack：入栈即获得滚动锁 + 背景 inert（不可交互语义），
 *    close 出栈同步释放并恢复焦点；closeOnEsc=false，忙态不被误触关闭；
 *  - setText 为同一实例、同一 DOM 节点的就地更新（不做「关闭再打开」假实现）。
 */
import { createVNode, render } from 'vue'
import BzLoading from './BzLoading.vue'
import {
  getBzDialogOrder,
  getBzDialogStackSize,
  nextBzDialogId,
  popBzDialog,
  pushBzDialog,
} from '../BzDialog/dialog-stack.ts'
import { registerDialogRoot, unregisterDialogRoot } from '../BzDialog/inert-guard.ts'
import type { BzLoadingHandle } from './BzLoading.types.ts'

export { default as BzLoading } from './BzLoading.vue'
export type { BzLoadingProps, BzLoadingHandle } from './BzLoading.types.ts'

interface LoadingEntry {
  id: number
  state: { text?: string; order: number }
  wrapper: HTMLDivElement
  closed: boolean
}

const entries: LoadingEntry[] = []

function paint(entry: LoadingEntry): void {
  render(createVNode(BzLoading, { ...entry.state }), entry.wrapper)
}

function destroy(entry: LoadingEntry, restoreFocus: boolean): void {
  const idx = entries.indexOf(entry)
  if (idx >= 0) entries.splice(idx, 1)
  popBzDialog(entry.id, { restoreFocus })
  render(null, entry.wrapper)
  entry.wrapper.remove()
  unregisterDialogRoot(entry.id)
}

/**
 * 打开全屏遮罩。text 可选：缺省仅渲染 spinner。
 * 句柄 close 幂等；setText 同实例就地更新（可在无文本启动后补文案）。
 */
export function openBzLoading(text?: string): BzLoadingHandle {
  const id = nextBzDialogId()
  const entry: LoadingEntry = {
    id,
    state: { text, order: getBzDialogStackSize() },
    wrapper: document.createElement('div'),
    closed: false,
  }
  entries.push(entry)
  document.body.appendChild(entry.wrapper)
  paint(entry)

  const layer = entry.wrapper.querySelector('.bz-loading-layer') as HTMLElement | null
  if (layer) {
    registerDialogRoot(id, layer)
    pushBzDialog(id, {
      closeOnEsc: false,
      // 忙态遮罩不响应关闭原语：不注册 onRequestClose（栈会吞掉栈顶 Esc，防止误触丢失进行中状态）
      restoreTarget: document.activeElement instanceof HTMLElement ? document.activeElement : null,
      // 无可聚焦面板：不抢占焦点、不启用 Tab 陷阱（背景交互由 inert 承担）
      panel: null,
    })
    entry.state.order = getBzDialogOrder(id)
    paint(entry)
  }

  return {
    close: () => {
      if (entry.closed) return
      entry.closed = true
      destroy(entry, true)
    },
    setText: (next: string) => {
      if (entry.closed) return
      entry.state.text = next
      paint(entry)
    },
  }
}

/** 关闭全部在屏遮罩 */
export function closeAllBzLoadings(): void {
  for (const entry of [...entries]) {
    if (entry.closed) continue
    entry.closed = true
    destroy(entry, true)
  }
}

/** 当前在屏遮罩数 */
export function getBzLoadingCount(): number {
  return entries.filter((entry) => !entry.closed).length
}

/** 测试隔离：立即卸载全部遮罩（不恢复焦点） */
export function resetBzLoadings(): void {
  for (const entry of [...entries]) {
    entry.closed = true
    destroy(entry, false)
  }
}
