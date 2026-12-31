export type BzSelectValue = string | number

export interface BzSelectOption {
  label: string
  value: BzSelectValue
  disabled?: boolean
  icon?: string
}

export interface BzSelectProps {
  modelValue?: BzSelectValue | BzSelectValue[] | null
  options: BzSelectOption[]
  placeholder?: string
  disabled?: boolean
  readonly?: boolean
  clearable?: boolean
  loading?: boolean
  invalid?: boolean
  multiple?: boolean
  filterable?: boolean
  emptyText?: string
  name?: string
  id?: string
  ariaLabel?: string
}

export interface BzSelectEmits {
  (e: 'update:modelValue', value: BzSelectValue | BzSelectValue[] | null): void
  (e: 'change', value: BzSelectValue | BzSelectValue[] | null): void
  (e: 'open'): void
  (e: 'close'): void
  (e: 'search', query: string): void
  (e: 'clear'): void
  (e: 'blur', event: FocusEvent): void
  (e: 'focus', event: FocusEvent): void
}
