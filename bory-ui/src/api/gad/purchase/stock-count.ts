import request from '@/utils/request'

import { normalizePage, normalizeRows, unwrapResponse } from '@/utils/gad/common/response'
import type { PageResult } from '@/types/gad/common/api'
import type {
  Id,
  StockCountActionCode,
  StockCountEntryPayload,
  StockCountQuery,
  StockCountRecountPayload,
  StockCountUpsertPayload,
  StockCountVO
} from '@/types/gad/purchase/stock-count'

const BASE_URL = '/gad/supply/stock/count'

function idPath(id: Id): string {
  return encodeURIComponent(String(id))
}


function newIdempotencyKey(): string {
  const cryptoApi = (globalThis as { crypto?: Crypto }).crypto
  if (cryptoApi && typeof cryptoApi.randomUUID === 'function') {
    return cryptoApi.randomUUID()
  }
  return `gad-sc-${Date.now()}-${Math.random().toString(36).slice(2, 12)}`
}

function idempotentHeaders(): Record<string, string> {
  return { 'Idempotency-Key': newIdempotencyKey() }
}

function toQueryDateTime(value?: string | null): string | undefined {
  const text = (value ?? '').trim()
  if (text === '') return undefined
  return text.replace(' ', 'T')
}

function toBodyDateTime(value?: string | null): string | null {
  const text = (value ?? '').trim()
  return text === '' ? null : text.replace('T', ' ').slice(0, 19)
}

function trimToNull(value?: string | null): string | null {
  const text = (value ?? '').trim()
  return text === '' ? null : text
}

function trimToUndefined(value?: string | null): string | undefined {
  const text = (value ?? '').trim()
  return text === '' ? undefined : text
}

function nullableId(value?: Id | null): string | null {
  const text = String(value ?? '').trim()
  return text === '' ? null : text
}

function toId(value: unknown): Id {
  return value === null || value === undefined ? '' : String(value)
}

function buildUpsertBody(data: StockCountUpsertPayload): Record<string, unknown> {
  return {
    countType: (data.countType ?? '').trim(),
    countScope: (data.countScope ?? '').trim(),
    locationId: nullableId(data.locationId),
    categoryId: nullableId(data.categoryId),
    plannedAt: toBodyDateTime(data.plannedAt),
    freezeStock: data.freezeStock,
    ownerId: nullableId(data.ownerId),
    remark: trimToNull(data.remark)
  }
}

async function postAction(
  id: Id,
  action: string,
  params: { comment?: string; reason?: string }
): Promise<void> {
  const query: Record<string, string> = {  }
  const comment = trimToUndefined(params.comment)
  if (comment !== undefined) query.comment = comment
  const reason = trimToUndefined(params.reason)
  if (reason !== undefined) query.reason = reason
  await request({
    url: `${BASE_URL}/${idPath(id)}/${action}`,
    method: 'post',
    params: query,
    headers: idempotentHeaders()
  })
}

export async function listStockCounts(query: StockCountQuery): Promise<PageResult<StockCountVO>> {
  const response = await request({
    url: `${BASE_URL}/list`,
    method: 'get',
    params: {
      status: trimToUndefined(query.status),
      countType: trimToUndefined(query.countType),
      countScope: trimToUndefined(query.countScope),
      locationId: trimToUndefined(query.locationId),
      ownerId: trimToUndefined(query.ownerId),
      keyword: trimToUndefined(query.keyword),
      beginDate: toQueryDateTime(query.beginDate),
      endDate: toQueryDateTime(query.endDate),
      pageNum: query.pageNum,
      pageSize: query.pageSize
    }
  })
  return normalizePage<StockCountVO>(unwrapResponse<unknown>(response))
}

export async function getStockCount(id: Id): Promise<StockCountVO> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}`,
    method: 'get',
    params: {  }
  })
  return unwrapResponse<StockCountVO>(response)
}

export async function getStockCountActions(id: Id): Promise<StockCountActionCode[]> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}/actions`,
    method: 'get',
    params: {  }
  })
  return normalizeRows<unknown>(unwrapResponse<unknown>(response)).filter(
    (item): item is StockCountActionCode => typeof item === 'string'
  )
}

export async function createStockCount(data: StockCountUpsertPayload): Promise<Id> {
  const response = await request({
    url: BASE_URL,
    method: 'post',
    data: buildUpsertBody(data),
    headers: idempotentHeaders()
  })
  return toId(unwrapResponse<unknown>(response))
}

export async function updateStockCount(id: Id, data: StockCountUpsertPayload): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}`,
    method: 'put',
    data: buildUpsertBody(data),
    headers: idempotentHeaders()
  })
}

export async function releaseStockCount(id: Id, itemIds?: Id[]): Promise<void> {
  const ids = (itemIds ?? []).map((itemId) => String(itemId).trim()).filter((itemId) => itemId !== '')
  await request({
    url: `${BASE_URL}/${idPath(id)}/release`,
    method: 'post',
    params: {  },
    data: ids.length > 0 ? { itemIds: ids } : {},
    headers: idempotentHeaders()
  })
}

export function startStockCount(id: Id): Promise<void> {
  return postAction(id, 'start', {  })
}

export async function removeStockCount(id: Id): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}`,
    method: 'delete',
    params: {  },
    headers: idempotentHeaders()
  })
}

export async function entryStockCount(id: Id, data: StockCountEntryPayload): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/entry`,
    method: 'post',
    params: {  },
    data: {
      items: (data.items ?? []).map((item) => ({
        lineId: String(item.lineId ?? '').trim(),
        countedQty: (item.countedQty ?? '').trim(),
        differenceReason: trimToNull(item.differenceReason)
      }))
    },
    headers: idempotentHeaders()
  })
}

export async function recountStockCount(id: Id, data: StockCountRecountPayload): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/recount`,
    method: 'post',
    params: {  },
    data: {
      items: (data.items ?? []).map((item) => ({
        lineId: String(item.lineId ?? '').trim(),
        recountQty: (item.recountQty ?? '').trim(),
        differenceReason: trimToNull(item.differenceReason)
      }))
    },
    headers: idempotentHeaders()
  })
}

export function submitStockCount(id: Id): Promise<void> {
  return postAction(id, 'submit', {  })
}

export function approveStockCount(id: Id, comment?: string): Promise<void> {
  return postAction(id, 'approve', { comment })
}

export function rejectStockCount(id: Id, reason: string): Promise<void> {
  return postAction(id, 'reject', { reason })
}

export function postStockCount(id: Id): Promise<void> {
  return postAction(id, 'post', {  })
}

export function cancelStockCount(id: Id, reason: string): Promise<void> {
  return postAction(id, 'cancel', { reason })
}
