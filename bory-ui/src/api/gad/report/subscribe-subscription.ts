import request from '@/utils/request'

import { normalizePage, unwrapResponse } from '@/utils/gad/common/response'
import type { PageResult } from '@/types/gad/common/api'
import type {
  ReportSubscriptionQuery,
  ReportSubscriptionStatusPayload,
  ReportSubscriptionUpsertPayload,
  ReportSubscriptionVO
} from '@/types/gad/report/subscribe-subscription'

/** GAD-11 报表订阅 API（`/gad/report/subscription`），写接口强制携带 Idempotency-Key。 */

const BASE_URL = '/gad/report/subscription'

type Id = string | number

function idPath(id: Id): string {
  return encodeURIComponent(String(id))
}


function trimToNull(value?: string | null): string | null {
  if (value === null || value === undefined) return null
  const text = value.trim()
  return text === '' ? null : text
}

function newIdempotencyKey(): string {
  const cryptoObj = (globalThis as { crypto?: Crypto }).crypto
  if (cryptoObj && typeof cryptoObj.randomUUID === 'function') {
    return cryptoObj.randomUUID()
  }
  return `gad-report-subscription-${Date.now()}-${Math.random().toString(36).slice(2, 12)}`
}

function idempotentHeaders(): Record<string, string> {
  return { 'Idempotency-Key': newIdempotencyKey() }
}

function upsertBody(data: ReportSubscriptionUpsertPayload): Record<string, unknown> {
  return {
    reportId: data.reportId.trim(),
    subscriptionName: trimToNull(data.subscriptionName),
    scheduleType: data.scheduleType,
    deliveryChannel: data.deliveryChannel,
    exportFormat: trimToNull(data.exportFormat),
    parameterConfig: trimToNull(data.parameterConfig),
    nextDeliveryAt: trimToNull(data.nextDeliveryAt),
    reason: trimToNull(data.reason)
  }
}

export async function listReportSubscriptions(
  query: ReportSubscriptionQuery
): Promise<PageResult<ReportSubscriptionVO>> {
  const response = await request({
    url: `${BASE_URL}/list`,
    method: 'get',
    params: {
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      reportId: trimToNull(query.reportId) ?? undefined,
      scheduleType: trimToNull(query.scheduleType) ?? undefined,
      subscriptionStatus: trimToNull(query.subscriptionStatus) ?? undefined,
      deliveryChannel: trimToNull(query.deliveryChannel) ?? undefined,
      keyword: trimToNull(query.keyword) ?? undefined
    }
  })
  return normalizePage<ReportSubscriptionVO>(unwrapResponse<unknown>(response))
}

export async function getReportSubscription(id: Id): Promise<ReportSubscriptionVO> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}`,
    method: 'get',
    params: {  }
  })
  return unwrapResponse<ReportSubscriptionVO>(response)
}

export async function createReportSubscription(
  data: ReportSubscriptionUpsertPayload
): Promise<string> {
  const response = await request({
    url: BASE_URL,
    method: 'post',
    data: upsertBody(data),
    headers: idempotentHeaders()
  })
  return unwrapResponse<string>(response)
}

export async function updateReportSubscription(
  id: Id,
  data: ReportSubscriptionUpsertPayload
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}`,
    method: 'put',
    data: upsertBody(data),
    headers: idempotentHeaders()
  })
}

export async function changeReportSubscriptionStatus(
  id: Id,
  payload: ReportSubscriptionStatusPayload
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/status`,
    method: 'post',
    params: {
      status: payload.status,
      reason: trimToNull(payload.reason) ?? undefined
    },
    headers: idempotentHeaders()
  })
}
