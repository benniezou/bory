export type BzRadioValue = string | number | boolean

export interface BzRadioProps {
  modelValue?: BzRadioValue
  value: BzRadioValue
  disabled?: boolean
  invalid?: boolean
  name?: string
}

export interface BzRadioEmits {
  (e: 'update:modelValue', value: BzRadioValue): void
  (e: 'change', value: BzRadioValue): void
}
