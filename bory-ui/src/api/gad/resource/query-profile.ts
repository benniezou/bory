import request from '@/utils/request'

import { normalizePage, unwrapResponse } from '@/utils/gad/common/response'
import type {
  ResourceQueryProfileQuery,
  ResourceQueryProfileUpsertPayload,
  ResourceQueryProfileVO
} from '@/types/gad/resource/query-profile'
import type { PageResult } from '@/types/gad/common/api'

const BASE_URL = '/gad/resource/query-profile'

type Id = string | number

function idPath(id: Id): string {
  return encodeURIComponent(String(id))
}


function newIdempotencyKey(): string {
  const cryptoApi = (globalThis as { crypto?: Crypto }).crypto
  if (cryptoApi && typeof cryptoApi.randomUUID === 'function') {
    return cryptoApi.randomUUID()
  }
  return `gad-res-qp-${Date.now()}-${Math.random().toString(36).slice(2, 12)}`
}

function idempotentHeaders(): Record<string, string> {
  return { 'Idempotency-Key': newIdempotencyKey() }
}

function toId(value: Id | null | undefined): string {
  return value === null || value === undefined ? '' : String(value)
}

function trimOrNull(value?: string | null): string | null {
  if (value === null || value === undefined) return null
  const text = value.trim()
  return text === '' ? null : text
}

function idOrNull(value?: Id | null): string | null {
  if (value === null || value === undefined) return null
  const text = String(value).trim()
  return text === '' ? null : text
}

function buildUpsertBody(data: ResourceQueryProfileUpsertPayload): Record<string, unknown> {
  return {
    employeeId: idOrNull(data.employeeId),
    profileCode: data.profileCode.trim(),
    profileName: data.profileName.trim(),
    queryConfig: data.queryConfig.trim(),
    columnConfig: trimOrNull(data.columnConfig),
    sortConfig: trimOrNull(data.sortConfig),
    isDefault: data.isDefault === 1 ? 1 : 0
  }
}

export async function listQueryProfiles(
  query: ResourceQueryProfileQuery
): Promise<PageResult<ResourceQueryProfileVO>> {
  const response = await request({
    url: `${BASE_URL}/list`,
    method: 'get',
    params: {
      employeeId: idOrNull(query.employeeId) ?? undefined,
      isDefault:
        query.isDefault === '' || query.isDefault === undefined ? undefined : query.isDefault,
      keyword: trimOrNull(query.keyword) ?? undefined,
      pageNum: query.pageNum,
      pageSize: query.pageSize
    }
  })
  return normalizePage<ResourceQueryProfileVO>(unwrapResponse<unknown>(response))
}

export async function getQueryProfile(id: Id): Promise<ResourceQueryProfileVO> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}`,
    method: 'get',
    params: {  }
  })
  return unwrapResponse<ResourceQueryProfileVO>(response)
}

export async function createQueryProfile(
  data: ResourceQueryProfileUpsertPayload
): Promise<string> {
  const response = await request({
    url: BASE_URL,
    method: 'post',
    data: buildUpsertBody(data),
    headers: idempotentHeaders()
  })
  return toId(unwrapResponse<Id | null>(response))
}

export async function updateQueryProfile(
  id: Id,
  data: ResourceQueryProfileUpsertPayload
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}`,
    method: 'put',
    data: buildUpsertBody(data),
    headers: idempotentHeaders()
  })
}

export async function deleteQueryProfile(id: Id): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}`,
    method: 'delete',
    params: {  },
    headers: idempotentHeaders()
  })
}

export async function setDefaultQueryProfile(id: Id): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/default`,
    method: 'post',
    params: {  },
    headers: idempotentHeaders()
  })
}
