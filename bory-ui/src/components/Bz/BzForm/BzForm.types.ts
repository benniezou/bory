export type BzFormLabelPosition = 'left' | 'top'
export type BzFormTrigger = 'blur' | 'change' | 'submit'

export interface BzFormRule {
  required?: boolean
  message?: string
  min?: number
  max?: number
  pattern?: RegExp
  validator?: (
    value: unknown,
    model: Record<string, unknown>,
  ) => boolean | string | void | Promise<boolean | string | void>
  trigger?: BzFormTrigger
}

export type BzFormRules = Record<string, BzFormRule | BzFormRule[]>

export interface BzFormProps {
  model: Record<string, unknown>
  rules?: BzFormRules
  disabled?: boolean
  labelPosition?: BzFormLabelPosition
  labelWidth?: string
  showRequiredMark?: boolean
}

export interface BzFormEmits {
  (e: 'submit', model: Record<string, unknown>): void
  (e: 'invalid', errors: Record<string, string>): void
}

export interface BzFormExpose {
  validate: () => Promise<boolean>
  validateField: (prop: string) => Promise<boolean>
  clearValidate: (prop?: string) => void
  resetFields: () => void
}
