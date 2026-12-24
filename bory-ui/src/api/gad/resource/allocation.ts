import request from '@/utils/request'

import { normalizePage, unwrapResponse } from '@/utils/gad/common/response'
import type { PageResult } from '@/types/gad/common/api'
import type {
  ResourceAllocationActionPayload,
  ResourceAllocationHistoryQuery,
  ResourceAllocationHistoryVO,
  ResourceAllocationQuery,
  ResourceAllocationVO
} from '@/types/gad/resource/allocation'

/**
 * GAD-03 资源调拨 API（`/gad/resource/allocation`）。
 *
 * - 覆盖端点：GET /list、GET /{id}、POST /{id}/end、POST /{id}/recall、POST /{id}/expire、GET /history；
 * - 终止/召回/到期动作均声明 Idempotency-Key 且要求填写变更原因；
 */

const BASE_URL = '/gad/resource/allocation'

type Id = string | number

function idPath(id: Id): string {
  return encodeURIComponent(String(id))
}

function trimText(value?: string | null): string | null {
  const text = (value ?? '').trim()
  return text === '' ? null : text
}

function newIdempotencyKey(): string {
  const cryptoObj = (globalThis as { crypto?: Crypto }).crypto
  if (cryptoObj && typeof cryptoObj.randomUUID === 'function') {
    return cryptoObj.randomUUID()
  }
  return `gad-resource-allocation-${Date.now()}-${Math.random().toString(36).slice(2, 12)}`
}

function idempotentHeaders(): Record<string, string> {
  return { 'Idempotency-Key': newIdempotencyKey() }
}

async function postAllocationAction(
  id: Id,
  action: 'end' | 'recall' | 'expire',
  data: ResourceAllocationActionPayload
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/${action}`,
    method: 'post',
    params: {  },
    data: { changeReason: (data.changeReason ?? '').trim() },
    headers: idempotentHeaders()
  })
}

// ---------------------------------------------------------------- 查询

export async function listResourceAllocations(
  query: ResourceAllocationQuery
): Promise<PageResult<ResourceAllocationVO>> {
  const response = await request({
    url: `${BASE_URL}/list`,
    method: 'get',
    params: {
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      resourceId: trimText(query.resourceId) ?? undefined,
      status: trimText(query.status) ?? undefined,
      targetType: trimText(query.targetType) ?? undefined,
      targetDeptId: trimText(query.targetDeptId) ?? undefined,
      targetEmployeeId: trimText(query.targetEmployeeId) ?? undefined,
      keyword: trimText(query.keyword) ?? undefined
    }
  })
  return normalizePage<ResourceAllocationVO>(unwrapResponse<unknown>(response))
}

export async function getResourceAllocation(id: Id): Promise<ResourceAllocationVO> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}`,
    method: 'get',
    params: {  }
  })
  return unwrapResponse<ResourceAllocationVO>(response)
}

export async function listResourceAllocationHistory(
  query: ResourceAllocationHistoryQuery
): Promise<PageResult<ResourceAllocationHistoryVO>> {
  const response = await request({
    url: `${BASE_URL}/history`,
    method: 'get',
    params: {
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      resourceId: trimText(query.resourceId) ?? undefined,
      allocationId: trimText(query.allocationId) ?? undefined,
      changeType: trimText(query.changeType) ?? undefined
    }
  })
  return normalizePage<ResourceAllocationHistoryVO>(unwrapResponse<unknown>(response))
}

// ---------------------------------------------------------------- 动作

export async function endResourceAllocation(
  id: Id,
  data: ResourceAllocationActionPayload
): Promise<void> {
  await postAllocationAction(id, 'end', data)
}

export async function recallResourceAllocation(
  id: Id,
  data: ResourceAllocationActionPayload
): Promise<void> {
  await postAllocationAction(id, 'recall', data)
}

export async function expireResourceAllocation(
  id: Id,
  data: ResourceAllocationActionPayload
): Promise<void> {
  await postAllocationAction(id, 'expire', data)
}
