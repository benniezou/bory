import type { TagType } from '@/utils/gad/common/display'

/** GAD-09 行政事务 - 印章统计报表（SEAL-01..07）类型契约。 */

export interface SealReportQuery {
  sealId?: string
  departmentId?: string
  currencyCode?: string
  fromDate?: string
  toDate?: string
  warningDays?: number | null
  asOfDate?: string
}

export interface SealArchiveReportVO {
  companyKey?: string | null
  companyName?: string | null
  sealType?: string | null
  sealStatus?: string | null
  count?: number | null
}

export interface SealUsageReportVO {
  companyKey?: string | null
  companyName?: string | null
  sealId?: string | null
  sealCode?: string | null
  sealName?: string | null
  month?: string | null
  departmentId?: string | null
  usageCount?: number | null
  totalDocumentCount?: number | null
}

export interface SealApplicationReportVO {
  companyKey?: string | null
  companyName?: string | null
  applicationStatus?: string | null
  count?: number | null
}

export interface SealContractReportVO {
  companyKey?: string | null
  companyName?: string | null
  currencyCode?: string | null
  documentType?: string | null
  contractCount?: number | null
  totalAmount?: string | null
}

export interface SealExpiryWarningVO {
  applicationId?: string | null
  applicationNo?: string | null
  detailId?: string | null
  sealId?: string | null
  sealCode?: string | null
  sealName?: string | null
  counterpartyName?: string | null
  documentType?: string | null
  documentAmount?: string | null
  currencyCode?: string | null
  expiryDate?: string | null
  expiryState?: string | null
  daysToExpiry?: number | null
  contractTerm?: number | null
  contractTermUnit?: string | null
  expiryManualFlag?: number | null
}

export interface SealCounterpartyReportVO {
  companyKey?: string | null
  companyName?: string | null
  counterpartyName?: string | null
  currencyCode?: string | null
  contractCount?: number | null
  totalAmount?: string | null
}

export type SealExpiryState = 'EXPIRED' | 'UPCOMING'

export const SEAL_EXPIRY_STATE_OPTIONS: Array<{
  value: SealExpiryState
  label: string
}> = [
  { value: 'EXPIRED', label: '已到期' },
  { value: 'UPCOMING', label: '即将到期' }
]

export function sealExpiryStateLabel(value?: string | null): string {
  if (!value) return '—'
  const found = SEAL_EXPIRY_STATE_OPTIONS.find((item) => item.value === value)
  return found ? found.label : value
}

export function sealExpiryStateTagType(value?: string | null): TagType {
  if (value === 'EXPIRED') return 'danger'
  if (value === 'UPCOMING') return 'warning'
  return 'info'
}
