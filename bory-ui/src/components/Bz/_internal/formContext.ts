import { inject, provide, type ComputedRef, type InjectionKey } from 'vue'
import type { BzFormRule, BzFormRules, BzFormTrigger } from './validation.ts'

export type BzFormLabelPosition = 'left' | 'right' | 'top'
export type BzFormAsteriskPosition = 'start' | 'end'

export interface BzFormItemHandle {
  uid: number
  prop?: string
  validate: (trigger?: BzFormTrigger) => Promise<boolean>
  clearValidate: () => void
  resetField: () => void
  focusControl: () => void
  scrollIntoView: () => void
  getError: () => string | undefined
}

export interface BzFormContext {
  model: Record<string, unknown>
  disabled: ComputedRef<boolean>
  labelPosition: ComputedRef<BzFormLabelPosition>
  labelWidth: ComputedRef<string | undefined>
  showRequiredMark: ComputedRef<boolean>
  showMessage: ComputedRef<boolean>
  inlineMessage: ComputedRef<boolean>
  requireAsteriskPosition: ComputedRef<BzFormAsteriskPosition>
  getRules: (prop?: string) => BzFormRule[]
  registerItem: (item: BzFormItemHandle) => void
  unregisterItem: (uid: number) => void
}

export interface BzFormItemContext {
  inputId: string
  labelId: string
  errorId: string
  hintId: string
  invalid: ComputedRef<boolean>
  disabled: ComputedRef<boolean>
  describedBy: ComputedRef<string | undefined>
  /**
   * 表单行是否真的渲染了 label 元素（`label` prop 或 `#label` 插槽）。
   * `button[role=switch]` / `div[role=combobox]` / 上传投放区都不是 labelable 元素，
   * `<label for>` 对它们不产生可访问名称 —— 这些控件只能靠 aria-labelledby 指到 labelId，
   * 而 labelId 只有在 label 真的渲染时才解析得到，故把「有没有 label」显式下发。
   */
  hasLabel: ComputedRef<boolean>
  onBlur: () => void
  onChange: () => void
}

export const BZ_FORM_CONTEXT_KEY: InjectionKey<BzFormContext> = Symbol('bz-form-context')
export const BZ_FORM_ITEM_CONTEXT_KEY: InjectionKey<BzFormItemContext> = Symbol('bz-form-item-context')

export function provideBzFormContext(context: BzFormContext): void {
  provide(BZ_FORM_CONTEXT_KEY, context)
}

export function useBzFormContext(): BzFormContext | null {
  return inject(BZ_FORM_CONTEXT_KEY, null)
}

export function provideBzFormItemContext(context: BzFormItemContext): void {
  provide(BZ_FORM_ITEM_CONTEXT_KEY, context)
}

export function useBzFormItemContext(): BzFormItemContext | null {
  return inject(BZ_FORM_ITEM_CONTEXT_KEY, null)
}

export type { BzFormRule, BzFormRules, BzFormTrigger }
