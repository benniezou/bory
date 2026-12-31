export type BzCheckboxValue = string | number | boolean

export interface BzCheckboxProps {
  modelValue?: boolean
  value?: BzCheckboxValue
  indeterminate?: boolean
  disabled?: boolean
  invalid?: boolean
  name?: string
  ariaLabel?: string
}

export interface BzCheckboxEmits {
  (e: 'update:modelValue', value: boolean): void
  (e: 'change', value: boolean): void
}
