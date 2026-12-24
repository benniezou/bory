import request from '@/utils/request'

import { normalizePage, normalizeRows, unwrapResponse } from '@/utils/gad/common/response'
import type {
  ContractQuery,
  ContractUpsertPayload,
  ContractVersionVO,
  ContractVO
} from '@/types/gad/base/contract'
import type { PageResult } from '@/types/gad/common/api'

/**
 * GAD-01.04 行政合同档案 API（`GadContractController`，基路径 `/gad/base/contract`）。
 *
 * - 所有写接口带 Idempotency-Key 请求头，每次调用生成新键；
 * - 动作接口审核意见/驳回原因/终止原因/关闭原因走 body；
 * - Snowflake ID 全程 string，路径参数做 URL 编码。
 */

const BASE_URL = '/gad/base/contract'

type Id = string | number

function idPath(id: Id): string {
  return encodeURIComponent(String(id))
}

function newIdempotencyKey(): string {
  const cryptoApi = (globalThis as { crypto?: Crypto }).crypto
  if (cryptoApi && typeof cryptoApi.randomUUID === 'function') {
    return cryptoApi.randomUUID()
  }
  return `gad-bct-${Date.now()}-${Math.random().toString(36).slice(2, 12)}`
}

function idempotentHeaders(): Record<string, string> {
  return { 'Idempotency-Key': newIdempotencyKey() }
}

function toId(value: Id | null | undefined): string {
  return value === null || value === undefined ? '' : String(value)
}

// ---------------------------------------------------------------- 查询

export async function listContracts(query: ContractQuery): Promise<PageResult<ContractVO>> {
  const response = await request({
    url: `${BASE_URL}/list`,
    method: 'get',
    params: {
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      status: query.status || undefined,
      contractType: query.contractType?.trim() || undefined,
      providerId: query.providerId?.trim() || undefined,
      keyword: query.keyword?.trim() || undefined
    }
  })
  return normalizePage<ContractVO>(unwrapResponse<unknown>(response))
}

export async function getContract(id: Id): Promise<ContractVO> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}`,
    method: 'get',
    params: {  }
  })
  return unwrapResponse<ContractVO>(response)
}

export async function listContractVersions(
  id: Id
): Promise<ContractVersionVO[]> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}/versions`,
    method: 'get',
    params: {  }
  })
  return normalizeRows<ContractVersionVO>(unwrapResponse<unknown>(response))
}

export async function listExpiringContracts(
  days = 30
): Promise<ContractVO[]> {
  const response = await request({
    url: `${BASE_URL}/expiring`,
    method: 'get',
    params: { days }
  })
  return normalizeRows<ContractVO>(unwrapResponse<unknown>(response))
}

// ---------------------------------------------------------------- 写入

export async function createContract(data: ContractUpsertPayload): Promise<string> {
  const response = await request({
    url: BASE_URL,
    method: 'post',
    data: { ...data},
    headers: idempotentHeaders()
  })
  return toId(unwrapResponse<Id | number>(response))
}

export async function updateContract(
  id: Id,
  data: ContractUpsertPayload
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}`,
    method: 'put',
    data: { ...data, id: undefined},
    headers: idempotentHeaders()
  })
}

// ---------------------------------------------------------------- 状态动作

export async function submitContract(id: Id): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/submit`,
    method: 'post',
    params: {  },
    headers: idempotentHeaders()
  })
}

export async function approveContract(
  id: Id,
  comment?: string
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/approve`,
    method: 'post',
    params: {  },
    data: comment && comment.trim() !== '' ? { comment: comment.trim() } : undefined,
    headers: idempotentHeaders()
  })
}

export async function rejectContract(
  id: Id,
  reason: string
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/reject`,
    method: 'post',
    params: {  },
    data: { reason: reason.trim() },
    headers: idempotentHeaders()
  })
}

export async function terminateContract(
  id: Id,
  reason: string
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/terminate`,
    method: 'post',
    params: {  },
    data: { reason: reason.trim() },
    headers: idempotentHeaders()
  })
}

export async function closeContract(
  id: Id,
  reason?: string
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/close`,
    method: 'post',
    params: {  },
    data: reason && reason.trim() !== '' ? { reason: reason.trim() } : undefined,
    headers: idempotentHeaders()
  })
}
