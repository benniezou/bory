import type { BzFormLabelPosition, BzFormRule, BzFormRules, BzFormTrigger } from '../BzForm/BzForm.types.ts'

export type {
  BzFormLabelPosition,
  BzFormRule,
  BzFormRules,
  BzFormTrigger,
}

export interface BzFormItemProps {
  prop?: string
  label?: string
  rules?: BzFormRule | BzFormRule[]
  required?: boolean
  hint?: string
  error?: string
}
