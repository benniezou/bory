export type ErpStatusTone = 'neutral' | 'info' | 'success' | 'warning' | 'danger'

export interface ErpStatusDefinition {
  label: string
  tone: ErpStatusTone
  icon?: string
}

export const DEFAULT_ERP_STATUS_REGISTRY: Readonly<Record<string, ErpStatusDefinition>> = {
  draft: { label: '草稿', tone: 'neutral' },
  pending: { label: '待处理', tone: 'warning' },
  approved: { label: '已通过', tone: 'info' },
  completed: { label: '已完成', tone: 'success' },
  rejected: { label: '已驳回', tone: 'danger' },
  cancelled: { label: '已取消', tone: 'neutral' },
}

export interface ResolvedErpStatus {
  label: string
  tone: ErpStatusTone
  icon?: string
  known: boolean
}

export function lookupDefaultErpStatus(
  status: string | number,
  domain = 'common',
): ErpStatusDefinition | undefined {
  if (domain !== 'common') return undefined
  return DEFAULT_ERP_STATUS_REGISTRY[String(status)]
}

export function resolveErpStatus(
  status: string | number,
  domain: string,
  provider: { get: (status: string | number, domain: string) => ErpStatusDefinition | undefined } | null,
  labelOverride?: string,
): ResolvedErpStatus {
  const fromProvider = provider?.get(status, domain)
  const definition = fromProvider ?? lookupDefaultErpStatus(status, domain)
  if (definition) {
    return {
      label: labelOverride !== undefined ? labelOverride : definition.label,
      tone: definition.tone,
      icon: definition.icon,
      known: true,
    }
  }
  return {
    label: labelOverride !== undefined ? labelOverride : String(status),
    tone: 'neutral',
    known: false,
  }
}
