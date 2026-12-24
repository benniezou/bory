import request from '@/utils/request'

import { normalizePage, normalizeRows, unwrapResponse } from '@/utils/gad/common/response'
import type { PageResult } from '@/types/gad/common/api'
import type {
  ResourceCategoryLifecycleVO,
  ResourceCategoryQuery,
  ResourceCategoryRollbackPayload,
  ResourceCategoryStatusPayload,
  ResourceCategoryUpsertPayload,
  ResourceCategoryVersionVO,
  ResourceCategoryVO
} from '@/types/gad/resource/category'

/**
 * GAD-03 办公资源分类配置 API（`/gad/resource/category`）。
 *
 * - 覆盖端点：GET /list、GET /{id}、POST /、PUT /{id}、POST /{id}/status、
 *   GET /{id}/versions、GET /{id}/lifecycle、POST /{id}/rollback；
 * - 所有写接口声明 Idempotency-Key，每次请求生成新 UUID；
 * - 列表与详情支持按范围、状态筛选。
 */

const BASE_URL = '/gad/resource/category'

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
  return `gad-resource-category-${Date.now()}-${Math.random().toString(36).slice(2, 12)}`
}

function idempotentHeaders(): Record<string, string> {
  return { 'Idempotency-Key': newIdempotencyKey() }
}

// ---------------------------------------------------------------- 查询

export async function listResourceCategories(
  query: ResourceCategoryQuery
): Promise<PageResult<ResourceCategoryVO>> {
  const response = await request({
    url: `${BASE_URL}/list`,
    method: 'get',
    params: {
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      parentId: trimText(query.parentId) ?? undefined,
      scopeType: trimText(query.scopeType) ?? undefined,
      status: trimText(query.status) ?? undefined,
      keyword: trimText(query.keyword) ?? undefined
    }
  })
  return normalizePage<ResourceCategoryVO>(unwrapResponse<unknown>(response))
}

export async function getResourceCategory(id: Id): Promise<ResourceCategoryVO> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}`,
    method: 'get',
    params: {  }
  })
  return unwrapResponse<ResourceCategoryVO>(response)
}

export async function listResourceCategoryVersions(
  id: Id
): Promise<ResourceCategoryVersionVO[]> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}/versions`,
    method: 'get',
    params: {  }
  })
  return normalizeRows<ResourceCategoryVersionVO>(unwrapResponse<unknown>(response))
}

export async function listResourceCategoryLifecycle(
  id: Id
): Promise<ResourceCategoryLifecycleVO[]> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}/lifecycle`,
    method: 'get',
    params: {  }
  })
  return normalizeRows<ResourceCategoryLifecycleVO>(unwrapResponse<unknown>(response))
}

// ---------------------------------------------------------------- 维护

export async function createResourceCategory(data: ResourceCategoryUpsertPayload): Promise<string> {
  const scopeType = data.scopeType
  const response = await request({
    url: BASE_URL,
    method: 'post',
    data: {
      parentId: trimText(data.parentId),
      categoryCode: (data.categoryCode ?? '').trim(),
      categoryName: (data.categoryName ?? '').trim(),
      managementModes: data.managementModes,
      defaultMode: trimText(data.defaultMode),
      description: trimText(data.description),
      scopeType,
      sortOrder: data.sortOrder ?? 0
    },
    headers: idempotentHeaders()
  })
  const created = unwrapResponse<string | number | null>(response)
  return created === null || created === undefined ? '' : String(created)
}

export async function updateResourceCategory(
  id: Id,
  data: ResourceCategoryUpsertPayload
): Promise<void> {
  const scopeType = data.scopeType
  await request({
    url: `${BASE_URL}/${idPath(id)}`,
    method: 'put',
    data: {
      parentId: trimText(data.parentId),
      categoryCode: (data.categoryCode ?? '').trim(),
      categoryName: (data.categoryName ?? '').trim(),
      managementModes: data.managementModes,
      defaultMode: trimText(data.defaultMode),
      description: trimText(data.description),
      scopeType,
      sortOrder: data.sortOrder ?? 0
    },
    headers: idempotentHeaders()
  })
}

export async function changeResourceCategoryStatus(
  id: Id,
  data: ResourceCategoryStatusPayload
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/status`,
    method: 'post',
    params: {  },
    data: {
      targetStatus: data.targetStatus,
      changeReason: trimText(data.changeReason),
      impactSnapshot: trimText(data.impactSnapshot)
    },
    headers: idempotentHeaders()
  })
}

export async function rollbackResourceCategory(
  id: Id,
  data: ResourceCategoryRollbackPayload
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/rollback`,
    method: 'post',
    params: {  },
    data: {
      targetVersionNo: data.targetVersionNo,
      actionReason: (data.actionReason ?? '').trim()
    },
    headers: idempotentHeaders()
  })
}
