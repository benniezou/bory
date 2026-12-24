import type { TagType } from '@/utils/gad/common/display'

import type { SealFileVO } from './seal'

/** GAD-09 行政事务 - 用印申请、实际用印记录类型契约（V2.1）。 */

export type SealApplicationStatus =
  | 'DRAFT'
  | 'PENDING_USE'
  | 'IN_USE'
  | 'COMPLETED'
  | 'CANCELLED'
export type SealContractTermUnit = 'YEAR' | 'MONTH' | 'DAY'
export type SealUsageStatus = 'PENDING' | 'IN_PROGRESS' | 'COMPLETED' | 'CANCELLED'
export type SealUsageResult = 'SUCCESS' | 'INCOMPLETE' | 'FAILED' | 'OTHER'

export type SealApplicationTagType = TagType | 'primary'

export interface SealApplicationQuery {
  pageNum: number
  pageSize: number
  applicationStatus?: string
  sealId?: string
  applicantEmployeeId?: string
  departmentId?: string
  keyword?: string
  useTimeFrom?: string
  useTimeTo?: string
}

export interface SealApplicationDetailInputPayload {
  id?: string | null
  counterpartyName: string
  documentType: string
  documentAmount: number | string | null
  currencyCode: string
  startDate: string
  contractTerm: number | null
  contractTermUnit: string
  expiryDate?: string | null
  expiryOverrideReason?: string | null
  documentFileId?: string | null
  documentFileRelationId?: string | null
  remark?: string | null
  sortOrder?: number | null
}

export interface SealApplicationUpsertPayload {
  sealId: string
  applicantEmployeeId: string
  useTime?: string | null
  reason: string
  remark?: string | null
  details: SealApplicationDetailInputPayload[]
}

/** 申请动作（登记/开始/完成/取消）可携带的实际用印初始信息。 */
export interface SealApplicationActionPayload {
  reason?: string | null
  remark?: string | null
  applicationId?: string | null
  usageTime?: string | null
  operatorEmployeeId?: string | null
  witnessEmployeeId?: string | null
  actualDocumentCount?: number | null
  usageResult?: string | null
  usageFileId?: string | null
  removeUsageFile?: boolean | null
}

export interface SealUsageRequestPayload {
  applicationId?: string | null
  usageTime?: string | null
  operatorEmployeeId?: string | null
  witnessEmployeeId?: string | null
  actualDocumentCount?: number | null
  usageResult?: string | null
  remark?: string | null
  usageFileId?: string | null
  removeUsageFile?: boolean | null
  reason?: string | null
}

export interface SealUsageQuery {
  pageNum: number
  pageSize: number
  applicationId?: string
  sealId?: string
  usageStatus?: string
  usageResult?: string
  operatorEmployeeId?: string
  keyword?: string
  usageTimeFrom?: string
  usageTimeTo?: string
}

export interface SealApplicationFilePayload {
  fileId: string
  fileCategory?: string | null
  relationId?: string | null
}

export interface SealApplicationVO {
  id: string
  applicationNo?: string | null
  sealId?: string | null
  sealCode?: string | null
  sealName?: string | null
  applicantEmployeeId?: string | null
  departmentId?: string | null
  useTime?: string | null
  reason?: string | null
  remark?: string | null
  applicationStatus?: string | null
  detailCount?: number | null
  createdBy?: string | null
  createdAt?: string | null
  updatedBy?: string | null
  updatedAt?: string | null
}

export interface SealApplicationDetailRowVO {
  id: string
  applicationId?: string | null
  counterpartyName?: string | null
  documentType?: string | null
  documentAmount?: string | null
  currencyCode?: string | null
  startDate?: string | null
  contractTerm?: number | null
  contractTermUnit?: string | null
  expiryDate?: string | null
  autoExpiryDate?: string | null
  expiryManualFlag?: number | null
  documentFileRelationId?: string | null
  documentFile?: SealFileVO | null
  remark?: string | null
  sortOrder?: number | null
  createdAt?: string | null
  updatedAt?: string | null
}

export interface SealUsageRecordVO {
  id: string
  usageNo?: string | null
  applicationId?: string | null
  applicationNo?: string | null
  sealId?: string | null
  sealCode?: string | null
  sealName?: string | null
  usageTime?: string | null
  operatorEmployeeId?: string | null
  witnessEmployeeId?: string | null
  actualDocumentCount?: number | null
  usageResult?: string | null
  usageStatus?: string | null
  usageFileRelationId?: string | null
  usageFile?: SealFileVO | null
  remark?: string | null
  createdBy?: string | null
  createdAt?: string | null
  updatedBy?: string | null
  updatedAt?: string | null
}

export interface SealApplicationDetailVO extends SealApplicationVO {
  details?: SealApplicationDetailRowVO[] | null
  applicationFiles?: SealFileVO[] | null
  usages?: SealUsageRecordVO[] | null
}

export const SEAL_APPLICATION_STATUS_OPTIONS: Array<{
  value: SealApplicationStatus
  label: string
}> = [
  { value: 'DRAFT', label: '草稿' },
  { value: 'PENDING_USE', label: '待用印' },
  { value: 'IN_USE', label: '用印中' },
  { value: 'COMPLETED', label: '已完成' },
  { value: 'CANCELLED', label: '已取消' }
]

export const SEAL_TERM_UNIT_OPTIONS: Array<{ value: SealContractTermUnit; label: string }> = [
  { value: 'YEAR', label: '年' },
  { value: 'MONTH', label: '月' },
  { value: 'DAY', label: '日' }
]

export const SEAL_USAGE_STATUS_OPTIONS: Array<{ value: SealUsageStatus; label: string }> = [
  { value: 'PENDING', label: '待用印' },
  { value: 'IN_PROGRESS', label: '用印中' },
  { value: 'COMPLETED', label: '已完成' },
  { value: 'CANCELLED', label: '已取消' }
]

export const SEAL_USAGE_RESULT_OPTIONS: Array<{ value: SealUsageResult; label: string }> = [
  { value: 'SUCCESS', label: '成功' },
  { value: 'INCOMPLETE', label: '未完成' },
  { value: 'FAILED', label: '失败' },
  { value: 'OTHER', label: '其他' }
]

export const SEAL_APPLICATION_EDITABLE_STATUSES: string[] = ['DRAFT']
export const SEAL_APPLICATION_CANCELLABLE_STATUSES: string[] = [
  'DRAFT',
  'PENDING_USE',
  'IN_USE'
]
export const SEAL_USAGE_EDITABLE_STATUSES: string[] = ['PENDING', 'IN_PROGRESS']
export const SEAL_USAGE_CANCELLABLE_STATUSES: string[] = ['PENDING', 'IN_PROGRESS']

export function sealApplicationStatusLabel(value?: string | null): string {
  if (!value) return '—'
  const found = SEAL_APPLICATION_STATUS_OPTIONS.find((item) => item.value === value)
  return found ? found.label : value
}

export function sealApplicationStatusTagType(value?: string | null): SealApplicationTagType {
  switch (value) {
    case 'DRAFT':
      return 'info'
    case 'PENDING_USE':
      return 'warning'
    case 'IN_USE':
      return 'primary'
    case 'COMPLETED':
      return 'success'
    case 'CANCELLED':
      return 'danger'
    default:
      return 'info'
  }
}

export function sealTermUnitLabel(value?: string | null): string {
  if (!value) return '—'
  const found = SEAL_TERM_UNIT_OPTIONS.find((item) => item.value === value)
  return found ? found.label : value
}

export function sealUsageStatusLabel(value?: string | null): string {
  if (!value) return '—'
  const found = SEAL_USAGE_STATUS_OPTIONS.find((item) => item.value === value)
  return found ? found.label : value
}

export function sealUsageStatusTagType(value?: string | null): TagType {
  switch (value) {
    case 'PENDING':
      return 'warning'
    case 'IN_PROGRESS':
      return 'warning'
    case 'COMPLETED':
      return 'success'
    case 'CANCELLED':
      return 'danger'
    default:
      return 'info'
  }
}

export function sealUsageResultLabel(value?: string | null): string {
  if (!value) return '—'
  const found = SEAL_USAGE_RESULT_OPTIONS.find((item) => item.value === value)
  return found ? found.label : value
}

export function sealUsageResultTagType(value?: string | null): TagType {
  switch (value) {
    case 'SUCCESS':
      return 'success'
    case 'INCOMPLETE':
      return 'warning'
    case 'FAILED':
      return 'danger'
    default:
      return 'info'
  }
}

/** 与后端 LocalDate.plusYears/plusMonths/plusDays 保持一致，用于表单实时预览。 */
export function computeAutoExpiryDate(
  startDate?: string | null,
  term?: number | null,
  unit?: string | null
): string {
  if (!startDate || !term || term <= 0 || !unit) return ''
  const parts = startDate.split('-').map((item) => Number(item))
  if (parts.length !== 3 || parts.some((item) => !Number.isFinite(item))) return ''
  const [year, month, day] = parts
  const date = new Date(Date.UTC(year, month - 1, day))
  if (
    date.getUTCFullYear() !== year ||
    date.getUTCMonth() !== month - 1 ||
    date.getUTCDate() !== day
  ) {
    return ''
  }
  const normalizedUnit = unit.toUpperCase()
  if (normalizedUnit === 'YEAR') {
    date.setUTCFullYear(date.getUTCFullYear() + term)
  } else if (normalizedUnit === 'MONTH') {
    date.setUTCMonth(date.getUTCMonth() + term)
  } else if (normalizedUnit === 'DAY') {
    date.setUTCDate(date.getUTCDate() + term)
  } else {
    return ''
  }
  const y = date.getUTCFullYear()
  const m = String(date.getUTCMonth() + 1).padStart(2, '0')
  const d = String(date.getUTCDate()).padStart(2, '0')
  if (y < 1 || y > 9999) return ''
  return `${String(y).padStart(4, '0')}-${m}-${d}`
}
