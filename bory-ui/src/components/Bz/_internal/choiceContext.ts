import { inject, provide, type ComputedRef, type InjectionKey } from 'vue'

export type BzChoiceValue = string | number | boolean

export interface BzCheckboxGroupContext {
  modelValue: ComputedRef<BzChoiceValue[]>
  disabled: ComputedRef<boolean>
  invalid: ComputedRef<boolean>
  name: ComputedRef<string | undefined>
  toggle: (value: BzChoiceValue, checked: boolean) => void
}

export interface BzRadioRegistration {
  value: BzChoiceValue
  isDisabled: () => boolean
  focus: () => void
  select: () => void
}

export interface BzRadioGroupContext {
  modelValue: ComputedRef<BzChoiceValue | undefined>
  disabled: ComputedRef<boolean>
  invalid: ComputedRef<boolean>
  name: ComputedRef<string | undefined>
  select: (value: BzChoiceValue) => void
  register: (item: BzRadioRegistration) => () => void
  handleArrow: (event: KeyboardEvent, current: BzRadioRegistration) => void
}

export const BZ_CHECKBOX_GROUP_KEY: InjectionKey<BzCheckboxGroupContext> = Symbol('bz-checkbox-group')
export const BZ_RADIO_GROUP_KEY: InjectionKey<BzRadioGroupContext> = Symbol('bz-radio-group')

export function provideBzCheckboxGroupContext(context: BzCheckboxGroupContext): void {
  provide(BZ_CHECKBOX_GROUP_KEY, context)
}
export function useBzCheckboxGroupContext(): BzCheckboxGroupContext | null {
  return inject(BZ_CHECKBOX_GROUP_KEY, null)
}
export function provideBzRadioGroupContext(context: BzRadioGroupContext): void {
  provide(BZ_RADIO_GROUP_KEY, context)
}
export function useBzRadioGroupContext(): BzRadioGroupContext | null {
  return inject(BZ_RADIO_GROUP_KEY, null)
}
