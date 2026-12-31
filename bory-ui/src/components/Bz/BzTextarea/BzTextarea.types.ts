/**
 * BzTextarea · T-17 衍生
 * 字号/圆角/内距复用控件令牌；高度由 rows / autosize 决定，不参与三档密度高度轴。
 */
export interface BzTextareaAutoSize {
  minRows?: number
  maxRows?: number
}

export interface BzTextareaProps {
  modelValue?: string
  rows?: number
  autosize?: boolean | BzTextareaAutoSize
  maxlength?: number
  disabled?: boolean
  readonly?: boolean
  invalid?: boolean
  id?: string
  name?: string
  placeholder?: string
  ariaLabel?: string
}

/** 事件契约（唯一出口；组件内 defineEmits 必须引用本接口，不再内联副本） */
export interface BzTextareaEmits {
  (e: 'update:modelValue', value: string): void
  (e: 'change', value: string): void
}
