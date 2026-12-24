/**
 * 统一来访管理类型（对齐后端 `/gad/visitor/visit` 合同）。
 *
 * 口径：
 * - 主表复用 `VisitorAppointmentVO`（含人员/要求/审核/物品/车辆），人员仅 `visitorId` 引用访客档案；
 * - 物品/车辆子表复用 `BelongingVO`/`VehicleVO` 与对应登记入参；
 * - 动作入参体均携带乐观锁 version。
 */

import type {
  Id,
  VisitorAppointmentStatus,
  VisitorAppointmentType,
  VisitorConfirmResult,
  VisitorSourceType
} from './appointment'
import type { BelongingCheckPayload, BelongingCreatePayload } from './belonging'
import type { VehicleCreatePayload } from './vehicle'

export type { Id }

export type VisitorCheckinMethod = 'MANUAL' | 'QR' | 'CARD' | 'DEVICE' | 'OTHER'
export type VisitorCheckoutMethod = 'MANUAL' | 'CARD' | 'DEVICE' | 'QR' | 'OTHER'
export type VisitorCheckoutResult = 'NORMAL' | 'EXCEPTION' | 'REQUIRES_REVIEW'
export type VisitorPassType = 'TEMPORARY' | 'VIP' | 'VEHICLE' | 'CONTRACTOR' | 'OTHER'
export type VisitorPassStatus = 'ISSUED' | 'RETURNED' | 'REVOKED' | 'LOST' | 'EXPIRED'

export interface VisitorVisitDecisionPayload {
  version: number
  decision: VisitorConfirmResult
  comment?: string
}

export interface VisitorVisitCheckinPayload {
  version: number
  checkinMethod?: VisitorCheckinMethod
  identityVerified?: boolean
  visitReason?: string
  receptionistId?: Id
  actualGuestCount?: number
  remark?: string
}

export interface VisitorVisitCheckoutPayload {
  version: number
  checkoutGateLocationId?: Id
  checkoutMethod?: VisitorCheckoutMethod
  passReturned?: boolean
  belongingsChecked?: boolean
  vehicleChecked?: boolean
  hostConfirmed?: boolean
  checkoutResult?: VisitorCheckoutResult
  exceptionNote?: string
}

export interface VisitorVisitReasonPayload {
  version: number
  reason: string
}

export interface VisitorVisitPassIssuePayload {
  version: number
  passType?: VisitorPassType
  passCardNo?: string
  validFrom?: string
  validTo?: string
}

export interface VisitorVisitPassExtendPayload {
  version: number
  validTo: string
}

export type VisitBelongingCreatePayload = BelongingCreatePayload
export type VisitBelongingCheckPayload = BelongingCheckPayload
export type VisitVehicleCreatePayload = VehicleCreatePayload

// ---------------------------------------------------------------- 展示口径

export const VISIT_CHECKIN_METHOD_OPTIONS: Array<{ value: VisitorCheckinMethod; label: string }> = [
  { value: 'MANUAL', label: '手工登记' },
  { value: 'QR', label: '二维码' },
  { value: 'CARD', label: '证件' },
  { value: 'DEVICE', label: '自助设备' },
  { value: 'OTHER', label: '其他' }
]

export const VISIT_CHECKOUT_METHOD_OPTIONS: Array<{ value: VisitorCheckoutMethod; label: string }> = [
  { value: 'MANUAL', label: '手工登记' },
  { value: 'CARD', label: '证件' },
  { value: 'DEVICE', label: '设备核验' },
  { value: 'QR', label: '二维码' },
  { value: 'OTHER', label: '其他' }
]

export const VISIT_CHECKOUT_RESULT_OPTIONS: Array<{ value: VisitorCheckoutResult; label: string }> = [
  { value: 'NORMAL', label: '正常' },
  { value: 'EXCEPTION', label: '异常' },
  { value: 'REQUIRES_REVIEW', label: '待复核' }
]

export const VISIT_PASS_TYPE_OPTIONS: Array<{ value: VisitorPassType; label: string }> = [
  { value: 'TEMPORARY', label: '临时' },
  { value: 'VIP', label: '贵宾' },
  { value: 'VEHICLE', label: '车辆' },
  { value: 'CONTRACTOR', label: '施工' },
  { value: 'OTHER', label: '其他' }
]

export const VISIT_PASS_STATUS_LABELS: Record<VisitorPassStatus, string> = {
  ISSUED: '已发放',
  RETURNED: '已归还',
  REVOKED: '已撤销',
  LOST: '已挂失',
  EXPIRED: '已过期'
}

export const VISIT_PASS_STATUS_TAG_TYPES: Record<
  VisitorPassStatus,
  'success' | 'warning' | 'info' | 'danger'
> = {
  ISSUED: 'success',
  RETURNED: 'info',
  REVOKED: 'danger',
  LOST: 'danger',
  EXPIRED: 'info'
}

/** 全部来访状态筛选项（顺序与业务流转一致） */
export const VISIT_STATUS_OPTIONS: Array<{ value: VisitorAppointmentStatus; label: string }> = [
  { value: 'DRAFT', label: '草稿' },
  { value: 'SUBMITTED', label: '待审核' },
  { value: 'CONFIRMED', label: '已确认' },
  { value: 'REJECTED', label: '已驳回' },
  { value: 'CANCELLED', label: '已取消' },
  { value: 'CHECKED_IN', label: '已登记待入厂' },
  { value: 'IN_SITE', label: '在厂' },
  { value: 'ABNORMAL', label: '异常' },
  { value: 'CHECKED_OUT', label: '已离访' },
  { value: 'NO_SHOW', label: '未到访' },
  { value: 'ARRIVED', label: '已到访' },
  { value: 'COMPLETED', label: '已完成' }
]

export const VISIT_SOURCE_TYPE_OPTIONS: Array<{ value: VisitorSourceType; label: string }> = [
  { value: 'APPOINTMENT', label: '来访预约' },
  { value: 'APPLICATION', label: '来访申请' },
  { value: 'WALK_IN', label: '临时来访' }
]

export const VISIT_APPOINTMENT_TYPE_OPTIONS: Array<{ value: VisitorAppointmentType; label: string }> = [
  { value: 'NORMAL', label: '普通来访' },
  { value: 'MEETING', label: '会议' },
  { value: 'INTERVIEW', label: '面试' },
  { value: 'DELIVERY', label: '送货' },
  { value: 'SERVICE', label: '服务' },
  { value: 'OTHER', label: '其他' }
]

export function visitPassStatusLabel(value?: string): string {
  if (!value) return '—'
  return VISIT_PASS_STATUS_LABELS[value as VisitorPassStatus] ?? value
}

export function visitPassStatusTagType(
  value?: string
): 'success' | 'warning' | 'info' | 'danger' {
  if (!value) return 'info'
  return VISIT_PASS_STATUS_TAG_TYPES[value as VisitorPassStatus] ?? 'info'
}

export function visitPassTypeLabel(value?: string): string {
  if (!value) return '—'
  return VISIT_PASS_TYPE_OPTIONS.find((item) => item.value === value)?.label ?? value
}

export function visitCheckinMethodLabel(value?: string): string {
  if (!value) return '—'
  return VISIT_CHECKIN_METHOD_OPTIONS.find((item) => item.value === value)?.label ?? value
}

export function visitCheckoutMethodLabel(value?: string): string {
  if (!value) return '—'
  return VISIT_CHECKOUT_METHOD_OPTIONS.find((item) => item.value === value)?.label ?? value
}

export function visitCheckoutResultLabel(value?: string): string {
  if (!value) return '—'
  return VISIT_CHECKOUT_RESULT_OPTIONS.find((item) => item.value === value)?.label ?? value
}
