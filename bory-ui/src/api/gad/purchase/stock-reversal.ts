import request from '@/utils/request'

import { normalizePage, normalizeRows, unwrapResponse } from '@/utils/gad/common/response'
import type { PageResult } from '@/types/gad/common/api'
import type {
  Id,
  StockReversalActionCode,
  StockReversalQuery,
  StockReversalUpsertPayload,
  StockReversalVO
} from '@/types/gad/purchase/stock-reversal'

const BASE_URL = '/gad/supply/stock/reversal'

function idPath(id: Id): string {
  return encodeURIComponent(String(id))
}


function newIdempotencyKey(): string {
  const cryptoApi = (globalThis as { crypto?: Crypto }).crypto
  if (cryptoApi && typeof cryptoApi.randomUUID === 'function') {
    return cryptoApi.randomUUID()
  }
  return `gad-sr-${Date.now()}-${Math.random().toString(36).slice(2, 12)}`
}

function idempotentHeaders(): Record<string, string> {
  return { 'Idempotency-Key': newIdempotencyKey() }
}

function trimToNull(value?: string | null): string | null {
  const text = (value ?? '').trim()
  return text === '' ? null : text
}

function trimToUndefined(value?: string | null): string | undefined {
  const text = (value ?? '').trim()
  return text === '' ? undefined : text
}

function toId(value: unknown): Id {
  return value === null || value === undefined ? '' : String(value)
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

export async function listStockReversals(query: StockReversalQuery): Promise<PageResult<StockReversalVO>> {
  const response = await request({
    url: `${BASE_URL}/list`,
    method: 'get',
    params: {
      status: trimToUndefined(query.status),
      originalType: trimToUndefined(query.originalType),
      keyword: trimToUndefined(query.keyword),
      pageNum: query.pageNum,
      pageSize: query.pageSize
    }
  })
  return normalizePage<StockReversalVO>(unwrapResponse<unknown>(response))
}

export async function getStockReversal(id: Id): Promise<StockReversalVO> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}`,
    method: 'get',
    params: {  }
  })
  return unwrapResponse<StockReversalVO>(response)
}

export async function getStockReversalActions(id: Id): Promise<StockReversalActionCode[]> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}/actions`,
    method: 'get',
    params: {  }
  })
  return normalizeRows<unknown>(unwrapResponse<unknown>(response)).filter(
    (item): item is StockReversalActionCode => typeof item === 'string'
  )
}

export async function createStockReversal(data: StockReversalUpsertPayload): Promise<Id> {
  const response = await request({
    url: BASE_URL,
    method: 'post',
    data: {
      originalTransactionId: String(data.originalTransactionId ?? '').trim(),
      reversalQty: trimToNull(data.reversalQty),
      reversalReason: (data.reversalReason ?? '').trim()
    },
    headers: idempotentHeaders()
  })
  return toId(unwrapResponse<unknown>(response))
}

export function submitStockReversal(id: Id): Promise<void> {
  return postAction(id, 'submit', {  })
}

export function approveStockReversal(id: Id, comment?: string): Promise<void> {
  return postAction(id, 'approve', { comment })
}

export function rejectStockReversal(id: Id, reason: string): Promise<void> {
  return postAction(id, 'reject', { reason })
}

export function postStockReversal(id: Id): Promise<void> {
  return postAction(id, 'post', {  })
}

export function cancelStockReversal(id: Id, reason: string): Promise<void> {
  return postAction(id, 'cancel', { reason })
}
