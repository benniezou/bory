import type { ErpStatusDefinition, ErpStatusTone } from './status-registry.ts'

export type { ErpStatusDefinition, ErpStatusTone }

export interface ErpStatusProvider {
  get: (status: string | number, domain: string) => ErpStatusDefinition | undefined
}

export interface ErpStatusProps {
  status: string | number
  domain?: string
  label?: string
}
