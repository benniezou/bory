/**
 * BzInputNumber · T-17
 * 高度与内距复用 --bz-comp-control-height / --bz-comp-control-padding-x，随 [data-bz-density] 三档变化。
 * 不提供组件级 size；不提供 density prop（冻结口径 #10）。
 */
export interface BzInputNumberProps {
  modelValue?: number | null
  min?: number
  max?: number
  step?: number
  /** 小数位；未传时不做取整 */
  precision?: number
  disabled?: boolean
  readonly?: boolean
  /** 是否显示 +/− 步进按钮，默认 true */
  controls?: boolean
  invalid?: boolean
  id?: string
  name?: string
  placeholder?: string
  ariaLabel?: string
}

export interface BzInputNumberEmits {
  (e: 'update:modelValue', value: number | null): void
  (e: 'change', value: number | null): void
  (e: 'focus', event: FocusEvent): void
  (e: 'blur', event: FocusEvent): void
}
