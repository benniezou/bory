import type { BzFloatingPlacement } from '../_internal/floating.ts'

/**
 * BzPopover · T-15 / S2-7
 * 与 BzTooltip 的分工：tooltip 是**非交互**的说明文本；popover 承载**可交互内容**
 * （表单片段、操作菜单）。因此 panel 用 role="dialog"，但不做焦点陷阱与滚动锁
 * （非模态），关闭条件 = 点击外部 / Esc / 受控 `modelValue` 变 false。
 *
 * 尺寸：不接受 `size`，也不能自建密度边界（密度随祖先 [data-bz-density] 继承）。
 */
export interface BzPopoverProps {
  /** 受控开合（v-model）；不传则内部维护（非受控）。`open` 只作事件，命名与 BzDialog 对齐 */
  modelValue?: boolean
  placement?: BzFloatingPlacement
  /** 触发方式：点击 / 悬停 / 聚焦 */
  trigger?: 'click' | 'hover' | 'focus'
  /** 与触发元素的间距（px 数值，仅用于浮层定位，不参与视觉尺寸） */
  offset?: number
  disabled?: boolean
  /** panel 的可访问名称（role=dialog 需要） */
  ariaLabel?: string
}

/** 事件契约（唯一出口；组件内 defineEmits 必须引用本接口，不再内联副本） */
export interface BzPopoverEmits {
  (e: 'update:modelValue', value: boolean): void
  (e: 'open'): void
  (e: 'close'): void
}
