import type { TagType } from '@/utils/gad/common/display'

/** GAD-09 行政事务 - 印章档案类型契约（V2.1，对应 `/gad/affair/seal`）。 */

export type SealType =
  | 'COMPANY'
  | 'CONTRACT'
  | 'FINANCE'
  | 'LEGAL'
  | 'PERSONNEL'
  | 'DEPARTMENT'
  | 'OTHER'
export type SealStatus = 'ACTIVE' | 'DISABLED' | 'LOST' | 'REVOKED'

export interface SealFileVO {
  relationId?: string | null
  fileId?: string | null
  originalName?: string | null
  fileCategory?: string | null
  fileExtension?: string | null
  mimeType?: string | null
  relationStatus?: string | null
}

export interface SealQuery {
  pageNum: number
  pageSize: number
  sealType?: string
  sealStatus?: string
  custodianEmployeeId?: string
  locationId?: string
  keyword?: string
}

export interface SealVO {
  id: string
  sealCode?: string | null
  sealName?: string | null
  sealType?: string | null
  custodianEmployeeId?: string | null
  locationId?: string | null
  sealStatus?: string | null
  imageFileRelationId?: string | null
  sealImage?: SealFileVO | null
  remark?: string | null
  createdBy?: string | null
  createdAt?: string | null
  updatedBy?: string | null
  updatedAt?: string | null
}

/** 印章编码由后端自动生成，表单不提交 sealCode。 */
export interface SealUpsertPayload {
  sealName: string
  sealType: string
  custodianEmployeeId: string
  locationId?: string | null
  imageFileId?: string | null
  imageFileRelationId?: string | null
  remark?: string | null
}

export interface SealStatusPayload {
  targetStatus: string
  reason?: string | null
}

export interface SealHistoryVO {
  id: string
  businessType?: string | null
  businessId?: string | null
  statusDimension?: string | null
  fromStatus?: string | null
  toStatus?: string | null
  actionCode?: string | null
  operatorId?: string | null
  operatorName?: string | null
  reason?: string | null
  createdAt?: string | null
}

export interface SealUploadResult {
  fileId: string
  fileName?: string
  originalFilename?: string
}

export const SEAL_TYPE_OPTIONS: Array<{ value: SealType; label: string }> = [
  { value: 'COMPANY', label: '公章' },
  { value: 'CONTRACT', label: '合同章' },
  { value: 'FINANCE', label: '财务章' },
  { value: 'LEGAL', label: '法定代表人章' },
  { value: 'PERSONNEL', label: '人事章' },
  { value: 'DEPARTMENT', label: '部门章' },
  { value: 'OTHER', label: '其他' }
]

export const SEAL_STATUS_OPTIONS: Array<{ value: SealStatus; label: string }> = [
  { value: 'ACTIVE', label: '启用' },
  { value: 'DISABLED', label: '停用' },
  { value: 'LOST', label: '遗失' },
  { value: 'REVOKED', label: '已撤销' }
]

const SEAL_NEXT_STATUSES: Record<string, SealStatus[]> = {
  ACTIVE: ['DISABLED', 'LOST', 'REVOKED'],
  DISABLED: ['ACTIVE', 'LOST', 'REVOKED'],
  LOST: ['REVOKED'],
  REVOKED: []
}

const HISTORY_ACTION_LABELS: Record<string, string> = {
  CREATE: '新增',
  UPDATE: '修改',
  STATUS_CHANGE: '状态变更',
  REGISTER: '登记申请',
  START_USE: '开始用印',
  COMPLETE_USE: '完成用印',
  CANCEL: '取消',
  EXPIRY_OVERRIDE: '到期日手工调整',
  DETAIL_CREATE: '新增明细',
  DETAIL_UPDATE: '修改明细',
  DETAIL_DELETE: '删除明细'
}

const HISTORY_DIMENSION_LABELS: Record<string, string> = {
  BUSINESS: '业务状态',
  FIELD_CHANGE: '字段变更'
}

export function sealNextStatuses(current?: string | null): SealStatus[] {
  if (!current) return []
  return SEAL_NEXT_STATUSES[current] ?? []
}

export function sealTypeLabel(value?: string | null): string {
  if (!value) return '—'
  const found = SEAL_TYPE_OPTIONS.find((item) => item.value === value)
  return found ? found.label : value
}

export function sealStatusLabel(value?: string | null): string {
  if (!value) return '—'
  const found = SEAL_STATUS_OPTIONS.find((item) => item.value === value)
  return found ? found.label : value
}

export function sealStatusTagType(value?: string | null): TagType {
  switch (value) {
    case 'ACTIVE':
      return 'success'
    case 'DISABLED':
      return 'warning'
    case 'LOST':
      return 'danger'
    case 'REVOKED':
      return 'info'
    default:
      return 'info'
  }
}

export function sealHistoryActionLabel(value?: string | null): string {
  if (!value) return '—'
  return HISTORY_ACTION_LABELS[value] ?? value
}

export function sealHistoryDimensionLabel(value?: string | null): string {
  if (!value) return '—'
  return HISTORY_DIMENSION_LABELS[value] ?? value
}

const HISTORY_STATUS_LABELS: Record<string, string> = {
  ACTIVE: '启用',
  DISABLED: '停用',
  LOST: '遗失',
  REVOKED: '已撤销',
  DRAFT: '草稿',
  PENDING: '待用印',
  PENDING_USE: '待用印',
  IN_PROGRESS: '用印中',
  IN_USE: '用印中',
  COMPLETED: '已完成',
  CANCELLED: '已取消'
}

/** 历史记录里的状态码按所属业务展示：印章、申请、用印三类状态共用此映射。 */
export function sealHistoryStatusLabel(
  dimension?: string | null,
  value?: string | null
): string {
  if (!value) return '—'
  if (dimension === 'FIELD_CHANGE') return value
  return HISTORY_STATUS_LABELS[value] ?? value
}
