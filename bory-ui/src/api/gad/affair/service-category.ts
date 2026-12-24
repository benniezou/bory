import request from '@/utils/request'

import { normalizePage, unwrapResponse } from '@/utils/gad/common/response'
import type { PageResult } from '@/types/gad/common/api'
import type {
  ServiceCatalogActionPayload,
  ServiceCategoryQuery,
  ServiceCategoryUpsertPayload,
  ServiceCategoryVO
} from '@/types/gad/affair/service-category'

/**
 * GAD-09 行政事务 - 行政服务分类 API（`/gad/affair/service-category`）。
 *
 * - 新增、修改规则见接口定义；
 * - 新增默认 ACTIVE，修改忽略 status（启停走 enable/disable）；
 * - 所有写接口声明 Idempotency-Key 请求头且服务端强制校验，每次调用生成新 UUID。
 */

const BASE_URL = '/gad/affair/service-category'

type Id = string | number

function idPath(id: Id): string {
  return encodeURIComponent(String(id))
}

function newIdempotencyKey(): string {
  const cryptoObj = (globalThis as { crypto?: Crypto }).crypto
  if (cryptoObj && typeof cryptoObj.randomUUID === 'function') {
    return cryptoObj.randomUUID()
  }
  return `gad-af-sc-${Date.now()}-${Math.random().toString(36).slice(2, 12)}`
}

function idempotentHeaders(): Record<string, string> {
  return { 'Idempotency-Key': newIdempotencyKey() }
}

function trimToNull(value?: string | null): string | null {
  if (value === null || value === undefined) return null
  const text = value.trim()
  return text === '' ? null : text
}

function upsertBody(data: ServiceCategoryUpsertPayload): Record<string, unknown> {
  return {
    categoryCode: data.categoryCode.trim(),
    categoryName: data.categoryName.trim(),
    parentId: trimToNull(data.parentId),
    description: trimToNull(data.description),
    sortOrder: data.sortOrder ?? null,
    status: trimToNull(data.status)
  }
}

export async function listServiceCategories(
  query: ServiceCategoryQuery
): Promise<PageResult<ServiceCategoryVO>> {
  const response = await request({
    url: `${BASE_URL}/list`,
    method: 'get',
    params: {
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      status: query.status?.trim() || undefined,
      parentId: query.parentId?.trim() || undefined,
      keyword: query.keyword?.trim() || undefined
    }
  })
  return normalizePage<ServiceCategoryVO>(unwrapResponse<unknown>(response))
}

export async function getServiceCategory(id: Id): Promise<ServiceCategoryVO> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}`,
    method: 'get',
    params: {  }
  })
  return unwrapResponse<ServiceCategoryVO>(response)
}

export async function createServiceCategory(data: ServiceCategoryUpsertPayload): Promise<string> {
  const response = await request({
    url: BASE_URL,
    method: 'post',
    data: upsertBody(data),
    headers: idempotentHeaders()
  })
  return unwrapResponse<string>(response)
}

export async function updateServiceCategory(
  id: Id,
  data: ServiceCategoryUpsertPayload
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}`,
    method: 'put',
    data: upsertBody(data),
    headers: idempotentHeaders()
  })
}

export async function enableServiceCategory(
  id: Id,
  data?: ServiceCatalogActionPayload
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/enable`,
    method: 'post',
    params: {  },
    data: {
      reason: trimToNull(data?.reason),
      comment: trimToNull(data?.comment)
    },
    headers: idempotentHeaders()
  })
}

export async function disableServiceCategory(
  id: Id,
  data?: ServiceCatalogActionPayload
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/disable`,
    method: 'post',
    params: {  },
    data: {
      reason: trimToNull(data?.reason),
      comment: trimToNull(data?.comment)
    },
    headers: idempotentHeaders()
  })
}
