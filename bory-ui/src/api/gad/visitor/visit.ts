import request from '@/utils/request'

import { normalizePage, normalizeRows, unwrapResponse } from '@/utils/gad/common/response'
import type {
  Id,
  VisitorAppointmentPage,
  VisitorAppointmentQueryParams,
  VisitorAppointmentUpdatePayload,
  VisitorAppointmentUpsertPayload,
  VisitorAppointmentVO
} from '@/types/gad/visitor/appointment'
import type { BelongingVO } from '@/types/gad/visitor/belonging'
import type { VehicleVO } from '@/types/gad/visitor/vehicle'
import type {
  VisitBelongingCheckPayload,
  VisitBelongingCreatePayload,
  VisitorVisitCheckinPayload,
  VisitorVisitCheckoutPayload,
  VisitorVisitDecisionPayload,
  VisitorVisitPassExtendPayload,
  VisitorVisitPassIssuePayload,
  VisitorVisitReasonPayload,
  VisitVehicleCreatePayload
} from '@/types/gad/visitor/visit'

/**
 * 统一来访管理 API（后端 `VisitorVisitController`，基路径 `/gad/visitor/visit`）。
 *
 * 契约要点：
 * - 主表 list/detail/create/update/submit/cancel/change 复用来访单合同；
 * - confirm/checkin/enter/reject/abnormal/checkout/pass/* 为统一生命周期动作；
 * - 物品/车辆为来访单子表，登记带 `Idempotency-Key`，后续动作携带 version。
 */

const BASE_URL = '/gad/visitor/visit'

function idPath(id: Id): string {
  return encodeURIComponent(id)
}

function newIdempotencyKey(): string {
  const subtle = (globalThis as { crypto?: Crypto }).crypto
  if (subtle && typeof subtle.randomUUID === 'function') {
    return subtle.randomUUID()
  }
  return `gad-vv-${Date.now()}-${Math.random().toString(36).slice(2, 12)}`
}

function idempotentHeaders(): Record<string, string> {
  return { 'Idempotency-Key': newIdempotencyKey() }
}

function toId(value: Id | number | null | undefined): Id {
  return value === null || value === undefined ? '' : String(value)
}

// ---------------------------------------------------------------- 主表

export async function listVisits(query: VisitorAppointmentQueryParams): Promise<VisitorAppointmentPage> {
  const response = await request({
    url: `${BASE_URL}/list`,
    method: 'get',
    params: { ...query }
  })
  return normalizePage<VisitorAppointmentVO>(unwrapResponse<unknown>(response))
}

export async function getVisit(id: Id): Promise<VisitorAppointmentVO> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}`,
    method: 'get',
    params: {}
  })
  return unwrapResponse<VisitorAppointmentVO>(response)
}

export async function createVisit(data: VisitorAppointmentUpsertPayload): Promise<Id> {
  const response = await request({
    url: BASE_URL,
    method: 'post',
    data: { ...data },
    headers: idempotentHeaders()
  })
  return toId(unwrapResponse<Id | number>(response))
}

export async function updateVisit(
  id: Id,
  data: VisitorAppointmentUpdatePayload
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}`,
    method: 'put',
    data: { ...data },
    headers: idempotentHeaders()
  })
}

export async function submitVisit(id: Id, params: { version: number }): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/submit`,
    method: 'post',
    params: { version: params.version },
    headers: idempotentHeaders()
  })
}

export async function cancelVisit(
  id: Id,
  params: { version: number; reason: string }
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/cancel`,
    method: 'post',
    params: { version: params.version, reason: params.reason },
    headers: idempotentHeaders()
  })
}

export async function changeVisit(
  id: Id,
  data: VisitorAppointmentUpdatePayload
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/change`,
    method: 'post',
    data: { ...data },
    headers: idempotentHeaders()
  })
}

// ---------------------------------------------------------------- 审核 / 入访 / 离访

export async function confirmVisit(id: Id, data: VisitorVisitDecisionPayload): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/confirm`,
    method: 'post',
    data: { ...data },
    headers: idempotentHeaders()
  })
}

export async function checkinVisit(id: Id, data: VisitorVisitCheckinPayload): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/checkin`,
    method: 'post',
    data: { ...data },
    headers: idempotentHeaders()
  })
}

export async function enterVisit(id: Id, params: { version: number }): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/enter`,
    method: 'post',
    params: { version: params.version },
    headers: idempotentHeaders()
  })
}

export async function rejectVisit(id: Id, data: VisitorVisitReasonPayload): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/reject`,
    method: 'post',
    data: { ...data },
    headers: idempotentHeaders()
  })
}

export async function abnormalVisit(id: Id, data: VisitorVisitReasonPayload): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/abnormal`,
    method: 'post',
    data: { ...data },
    headers: idempotentHeaders()
  })
}

export async function checkoutVisit(id: Id, data: VisitorVisitCheckoutPayload): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/checkout`,
    method: 'post',
    data: { ...data },
    headers: idempotentHeaders()
  })
}

// ---------------------------------------------------------------- 通行证

export async function issueVisitPass(
  id: Id,
  data: VisitorVisitPassIssuePayload
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/pass/issue`,
    method: 'post',
    data: { ...data },
    headers: idempotentHeaders()
  })
}

export async function returnVisitPass(id: Id, params: { version: number }): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/pass/return`,
    method: 'post',
    params: { version: params.version },
    headers: idempotentHeaders()
  })
}

export async function revokeVisitPass(id: Id, data: VisitorVisitReasonPayload): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/pass/revoke`,
    method: 'post',
    data: { ...data },
    headers: idempotentHeaders()
  })
}

export async function loseVisitPass(id: Id, data: VisitorVisitReasonPayload): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/pass/lost`,
    method: 'post',
    data: { ...data },
    headers: idempotentHeaders()
  })
}

export async function extendVisitPass(
  id: Id,
  data: VisitorVisitPassExtendPayload
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/pass/extend`,
    method: 'post',
    data: { ...data },
    headers: idempotentHeaders()
  })
}

// ---------------------------------------------------------------- 物品子表

export async function listVisitBelongings(id: Id): Promise<BelongingVO[]> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}/belongings`,
    method: 'get',
    params: {}
  })
  return normalizeRows<BelongingVO>(unwrapResponse<unknown>(response))
}

export async function createVisitBelonging(
  id: Id,
  data: VisitBelongingCreatePayload
): Promise<Id> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}/belongings`,
    method: 'post',
    data: { ...data },
    headers: idempotentHeaders()
  })
  return toId(unwrapResponse<Id | number>(response))
}

export async function approveVisitBelonging(
  id: Id,
  belongingId: Id,
  params: { version: number; result: 'APPROVED' | 'REJECTED'; remark?: string }
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/belongings/${idPath(belongingId)}/approve`,
    method: 'post',
    params: {
      version: params.version,
      result: params.result,
      remark: params.remark
    },
    headers: idempotentHeaders()
  })
}

export async function checkVisitBelonging(
  id: Id,
  belongingId: Id,
  data: VisitBelongingCheckPayload
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/belongings/${idPath(belongingId)}/check`,
    method: 'post',
    data: { ...data },
    headers: idempotentHeaders()
  })
}

// ---------------------------------------------------------------- 车辆子表

export async function listVisitVehicles(id: Id): Promise<VehicleVO[]> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}/vehicles`,
    method: 'get',
    params: {}
  })
  return normalizeRows<VehicleVO>(unwrapResponse<unknown>(response))
}

export async function createVisitVehicle(
  id: Id,
  data: VisitVehicleCreatePayload
): Promise<Id> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}/vehicles`,
    method: 'post',
    data: { ...data },
    headers: idempotentHeaders()
  })
  return toId(unwrapResponse<Id | number>(response))
}

export async function entryVisitVehicle(
  id: Id,
  vehicleId: Id,
  params: { version: number; entryAt?: string }
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/vehicles/${idPath(vehicleId)}/entry`,
    method: 'post',
    params: { version: params.version, entryAt: params.entryAt },
    headers: idempotentHeaders()
  })
}

export async function exitVisitVehicle(
  id: Id,
  vehicleId: Id,
  params: { version: number; exitAt?: string }
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/vehicles/${idPath(vehicleId)}/exit`,
    method: 'post',
    params: { version: params.version, exitAt: params.exitAt },
    headers: idempotentHeaders()
  })
}

export async function parkingVisitVehicle(
  id: Id,
  vehicleId: Id,
  data: { version: number; parkingLocationId: Id; parkingSpace?: string }
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/vehicles/${idPath(vehicleId)}/parking`,
    method: 'post',
    data: { ...data },
    headers: idempotentHeaders()
  })
}
