export type BzCheckboxGroupValue = string | number | boolean

export interface BzCheckboxGroupProps {
  modelValue?: BzCheckboxGroupValue[]
  disabled?: boolean
  invalid?: boolean
  name?: string
}

export interface BzCheckboxGroupEmits {
  (e: 'update:modelValue', value: BzCheckboxGroupValue[]): void
  (e: 'change', value: BzCheckboxGroupValue[]): void
}
