/**
 * BzInput 类型契约（EP-10-02B-00 §4）
 */
export type BzInputType = 'text' | 'password' | 'number' | 'search' | 'email' | 'tel'

export interface BzInputProps {
  /** v-model；null/undefined 运行时按空串展示，对外 emit 始终为 string */
  modelValue?: string | number
  type?: BzInputType
  placeholder?: string
  name?: string
  id?: string
  autocomplete?: string
  maxlength?: number
  disabled?: boolean
  readonly?: boolean
  clearable?: boolean
  invalid?: boolean
}

export interface BzInputExpose {
  focus(options?: FocusOptions): void
  blur(): void
}

export interface BzInputEmits {
  (e: 'update:modelValue', value: string): void
  (e: 'change', value: string): void
  (e: 'clear'): void
  (e: 'focus', event: FocusEvent): void
  (e: 'blur', event: FocusEvent): void
  (e: 'enter', event: KeyboardEvent): void
}
