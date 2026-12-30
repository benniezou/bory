/**
 * BzInput 类型契约
 */
export type BzInputSize = 'small' | 'default' | 'large'
export type BzInputValue = string | number | null | undefined

export interface BzInputProps {
  /** v-model，支持 string / number / null */
  modelValue?: BzInputValue
  size?: BzInputSize
  placeholder?: string
  disabled?: boolean
  readonly?: boolean
  /** 有值且非禁用时显示清空按钮 */
  clearable?: boolean
  /** 错误态：红色边框 + aria-invalid */
  invalid?: boolean
  /** 原生 input type */
  type?: string
  name?: string
  autocomplete?: string
}

export interface BzInputEmits {
  (e: 'update:modelValue', value: string): void
  (e: 'input', value: string, event: Event): void
  (e: 'clear'): void
  (e: 'focus', event: FocusEvent): void
  (e: 'blur', event: FocusEvent): void
}
