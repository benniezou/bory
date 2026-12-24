import request from '@/utils/request'

import { normalizePage, normalizeRows, unwrapResponse } from '@/utils/gad/common/response'
import type { PageResult } from '@/types/gad/common/api'
import type { SealHistoryVO } from '@/types/gad/affair/seal'
import type {
  SealUsageQuery,
  SealUsageRecordVO,
  SealUsageRequestPayload
} from '@/types/gad/affair/seal-application'

/** GAD-09 行政事务 - 实际用印记录 API（`/gad/affair/seal-usage`，V2.1，独立于申请状态维护）。 */

const BASE_URL = '/gad/affair/seal-usage'

type Id = string | number

function idPath(id: Id): string {
  return encodeURIComponent(String(id))
}

function newIdempotencyKey(): string {
  const cryptoObj = (globalThis as { crypto?: Crypto }).crypto
  if (cryptoObj && typeof cryptoObj.randomUUID === 'function') {
    return cryptoObj.randomUUID()
  }
  return `gad-af-su-${Date.now()}-${Math.random().toString(36).slice(2, 12)}`
}

function idempotentHeaders(): Record<string, string> {
  return { 'Idempotency-Key': newIdempotencyKey() }
}

function trimToNull(value?: string | null): string | null {
  if (value === null || value === undefined) return null
  const text = value.trim()
  return text === '' ? null : text
}

function toSpaceDateTime(value?: string | null): string | undefined {
  const text = (value ?? '').trim()
  if (text === '') return undefined
  return text.replace('T', ' ').slice(0, 19)
}

function usageBody(data: SealUsageRequestPayload): Record<string, unknown> {
  return {
    applicationId: trimToNull(data.applicationId),
    usageTime: toSpaceDateTime(data.usageTime),
    operatorEmployeeId: trimToNull(data.operatorEmployeeId),
    witnessEmployeeId: trimToNull(data.witnessEmployeeId),
    actualDocumentCount: data.actualDocumentCount ?? null,
    usageResult: trimToNull(data.usageResult),
    remark: trimToNull(data.remark),
    usageFileId: trimToNull(data.usageFileId),
    removeUsageFile: data.removeUsageFile === true,
    reason: trimToNull(data.reason)
  }
}

export async function listSealUsages(query: SealUsageQuery): Promise<PageResult<SealUsageRecordVO>> {
  const response = await request({
    url: `${BASE_URL}/list`,
    method: 'get',
    params: {
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      applicationId: query.applicationId?.trim() || undefined,
      sealId: query.sealId?.trim() || undefined,
      usageStatus: query.usageStatus?.trim() || undefined,
      usageResult: query.usageResult?.trim() || undefined,
      operatorEmployeeId: query.operatorEmployeeId?.trim() || undefined,
      keyword: query.keyword?.trim() || undefined,
      usageTimeFrom: toSpaceDateTime(query.usageTimeFrom),
      usageTimeTo: toSpaceDateTime(query.usageTimeTo)
    }
  })
  return normalizePage<SealUsageRecordVO>(unwrapResponse<unknown>(response))
}

export async function getSealUsage(id: Id): Promise<SealUsageRecordVO> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}`,
    method: 'get'
  })
  return unwrapResponse<SealUsageRecordVO>(response)
}

export async function getSealUsageHistory(id: Id): Promise<SealHistoryVO[]> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}/history`,
    method: 'get'
  })
  return normalizeRows<SealHistoryVO>(unwrapResponse<unknown>(response))
}

export async function createSealUsage(data: SealUsageRequestPayload): Promise<string> {
  const response = await request({
    url: BASE_URL,
    method: 'post',
    data: usageBody(data),
    headers: idempotentHeaders()
  })
  return unwrapResponse<string>(response)
}

export async function updateSealUsage(
  id: Id,
  data: SealUsageRequestPayload
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}`,
    method: 'put',
    data: usageBody(data),
    headers: idempotentHeaders()
  })
}

export async function startSealUsage(
  id: Id,
  data?: SealUsageRequestPayload
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/start`,
    method: 'post',
    data: usageBody(data ?? {}),
    headers: idempotentHeaders()
  })
}

export async function completeSealUsage(
  id: Id,
  data?: SealUsageRequestPayload
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/complete`,
    method: 'post',
    data: usageBody(data ?? {}),
    headers: idempotentHeaders()
  })
}

export async function cancelSealUsage(
  id: Id,
  data?: SealUsageRequestPayload
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/cancel`,
    method: 'post',
    data: usageBody(data ?? {}),
    headers: idempotentHeaders()
  })
}
