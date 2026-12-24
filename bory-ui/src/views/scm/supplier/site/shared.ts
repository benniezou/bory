export type TagType = 'primary' | 'success' | 'info' | 'warning' | 'danger'

export interface LabeledOption {
  label: string
  value: string
  tagType?: TagType
}

export const siteStatusOptions: LabeledOption[] = [
  { label: '草稿', value: 'DRAFT', tagType: 'info' },
  { label: '待审核', value: 'PENDING_REVIEW', tagType: 'warning' },
  { label: '启用', value: 'ACTIVE', tagType: 'success' },
  { label: '暂停', value: 'SUSPENDED', tagType: 'warning' },
  { label: '已关闭', value: 'CLOSED', tagType: 'danger' },
]

export const siteCreateStatusOptions: LabeledOption[] = [
  { label: '草稿', value: 'DRAFT', tagType: 'info' },
  { label: '待审核', value: 'PENDING_REVIEW', tagType: 'warning' },
  { label: '启用', value: 'ACTIVE', tagType: 'success' },
]

export const siteUsageOptions: LabeledOption[] = [
  { label: '办公', value: 'OFFICE' },
  { label: '生产', value: 'PRODUCTION' },
  { label: '仓储', value: 'WAREHOUSE' },
  { label: '发货', value: 'SHIPPING' },
  { label: '服务', value: 'SERVICE' },
  { label: '其他', value: 'OTHER' },
]

/** 状态流转表（与后端 ScmSupplierSiteConstants 保持一致） */
export const siteStatusTransitions: Record<string, string[]> = {
  DRAFT: ['DRAFT', 'PENDING_REVIEW', 'ACTIVE', 'CLOSED'],
  PENDING_REVIEW: ['PENDING_REVIEW', 'DRAFT', 'ACTIVE', 'CLOSED'],
  ACTIVE: ['ACTIVE', 'SUSPENDED', 'CLOSED'],
  SUSPENDED: ['SUSPENDED', 'ACTIVE', 'CLOSED'],
  CLOSED: ['CLOSED'],
}

export function siteStatusLabel(value?: string): string {
  return siteStatusOptions.find((item) => item.value === value)?.label || value || '-'
}

export function siteStatusTagType(value?: string): TagType {
  return siteStatusOptions.find((item) => item.value === value)?.tagType || 'info'
}

export function siteUsageLabel(value?: string): string {
  return siteUsageOptions.find((item) => item.value === value)?.label || value || '-'
}

/** 编辑时按当前状态过滤可选状态（只展示合法流转） */
export function siteStatusOptionsForEdit(currentStatus?: string): LabeledOption[] {
  if (!currentStatus) return siteStatusOptions
  const allowed = siteStatusTransitions[currentStatus] || [currentStatus]
  return siteStatusOptions.filter((item) => allowed.includes(item.value))
}

export function formatAddress(row: {
  countryCode?: string
  province?: string
  city?: string
  district?: string
  address?: string
}): string {
  const parts = [row.countryCode, row.province, row.city, row.district, row.address]
    .map((part) => part?.trim())
    .filter(Boolean)
  return parts.length ? parts.join(' ') : '-'
}

export function prettySnapshot(snapshot?: string): string {
  if (!snapshot) return '-'
  try {
    return JSON.stringify(JSON.parse(snapshot), null, 2)
  } catch {
    return snapshot
  }
}

export function trimToUndefined(value?: string): string | undefined {
  const trimmed = value?.trim()
  return trimmed ? trimmed : undefined
}

export function upperOrUndefined(value?: string): string | undefined {
  const trimmed = value?.trim().toUpperCase()
  return trimmed ? trimmed : undefined
}
