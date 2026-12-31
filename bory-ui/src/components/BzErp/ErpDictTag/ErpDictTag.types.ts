import type { ErpStatusTone } from '../ErpStatus/ErpStatus.types.ts'

export interface ErpDictOption {
  label: string
  value: string | number | boolean
  tone?: ErpStatusTone
}

export interface ErpDictProvider {
  get: (dictType: string) => ErpDictOption[] | undefined
}

export type ErpDictValue = string | number | boolean

export interface ErpDictTagProps {
  value?: ErpDictValue | ErpDictValue[] | null
  options?: ErpDictOption[]
  dictType?: string
  provider?: ErpDictProvider
  separator?: string
  showValue?: boolean
}
