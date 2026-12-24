import request from '@/utils/request'

import { normalizePage, normalizeRows, unwrapResponse } from '@/utils/gad/common/response'
import type { PageResult } from '@/types/gad/common/api'
import type {
  SealHistoryVO,
  SealQuery,
  SealStatusPayload,
  SealUpsertPayload,
  SealVO
} from '@/types/gad/affair/seal'

/**
 * GAD-09 行政事务 - 印章档案 API（`/gad/affair/seal`，V2.1）。
 *
 * - 印章编码由后端自动生成，新增/修改均不提交 sealCode；
 * - 状态变更 `POST /{id}/status`，请求体 `{ targetStatus, reason }`；
 * - 状态历史 `GET /{id}/history` 读取状态变更与字段调整记录（不含审批记录）；
 * - 所有写接口强制校验 Idempotency-Key，每次调用生成新 UUID。
 */

const BASE_URL = '/gad/affair/seal'

type Id = string | number

function idPath(id: Id): string {
  return encodeURIComponent(String(id))
}

function newIdempotencyKey(): string {
  const cryptoObj = (globalThis as { crypto?: Crypto }).crypto
  if (cryptoObj && typeof cryptoObj.randomUUID === 'function') {
    return cryptoObj.randomUUID()
  }
  return `gad-af-seal-${Date.now()}-${Math.random().toString(36).slice(2, 12)}`
}

function idempotentHeaders(): Record<string, string> {
  return { 'Idempotency-Key': newIdempotencyKey() }
}

function trimToNull(value?: string | null): string | null {
  if (value === null || value === undefined) return null
  const text = value.trim()
  return text === '' ? null : text
}

function upsertBody(data: SealUpsertPayload): Record<string, unknown> {
  return {
    sealName: data.sealName.trim(),
    sealType: data.sealType.trim(),
    custodianEmployeeId: data.custodianEmployeeId.trim(),
    locationId: trimToNull(data.locationId),
    imageFileId: trimToNull(data.imageFileId),
    imageFileRelationId: trimToNull(data.imageFileRelationId),
    remark: trimToNull(data.remark)
  }
}

export async function listSeals(query: SealQuery): Promise<PageResult<SealVO>> {
  const response = await request({
    url: `${BASE_URL}/list`,
    method: 'get',
    params: {
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      sealType: query.sealType?.trim() || undefined,
      sealStatus: query.sealStatus?.trim() || undefined,
      custodianEmployeeId: query.custodianEmployeeId?.trim() || undefined,
      locationId: query.locationId?.trim() || undefined,
      keyword: query.keyword?.trim() || undefined
    }
  })
  return normalizePage<SealVO>(unwrapResponse<unknown>(response))
}

export async function getSeal(id: Id): Promise<SealVO> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}`,
    method: 'get'
  })
  return unwrapResponse<SealVO>(response)
}

export async function getSealHistory(id: Id): Promise<SealHistoryVO[]> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}/history`,
    method: 'get'
  })
  return normalizeRows<SealHistoryVO>(unwrapResponse<unknown>(response))
}

export async function createSeal(data: SealUpsertPayload): Promise<string> {
  const response = await request({
    url: BASE_URL,
    method: 'post',
    data: upsertBody(data),
    headers: idempotentHeaders()
  })
  return unwrapResponse<string>(response)
}

export async function updateSeal(id: Id, data: SealUpsertPayload): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}`,
    method: 'put',
    data: upsertBody(data),
    headers: idempotentHeaders()
  })
}

export async function changeSealStatus(
  id: Id,
  data: SealStatusPayload
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/status`,
    method: 'post',
    data: {
      targetStatus: data.targetStatus.trim(),
      reason: trimToNull(data.reason)
    },
    headers: idempotentHeaders()
  })
}
