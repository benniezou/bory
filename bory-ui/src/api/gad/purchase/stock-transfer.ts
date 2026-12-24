import request from '@/utils/request'

import { normalizePage, normalizeRows, unwrapResponse } from '@/utils/gad/common/response'
import type { PageResult } from '@/types/gad/common/api'
import type {
  Id,
  StockTransferActionCode,
  StockTransferQuery,
  StockTransferReceivePayload,
  StockTransferUpsertPayload,
  StockTransferVO
} from '@/types/gad/purchase/stock-transfer'

const BASE_URL = '/gad/supply/stock/transfer'

function idPath(id: Id): string {
  return encodeURIComponent(String(id))
}


function newIdempotencyKey(): string {
  const cryptoApi = (globalThis as { crypto?: Crypto }).crypto
  if (cryptoApi && typeof cryptoApi.randomUUID === 'function') {
    return cryptoApi.randomUUID()
  }
  return `gad-st-${Date.now()}-${Math.random().toString(36).slice(2, 12)}`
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

function buildUpsertBody(data: StockTransferUpsertPayload): Record<string, unknown> {
  return {
    transferDate: toBodyDateTime(data.transferDate),
    sourceLocationId: String(data.sourceLocationId ?? '').trim(),
    targetLocationId: String(data.targetLocationId ?? '').trim(),
    applicantId: nullableId(data.applicantId),
    transferReason: (data.transferReason ?? '').trim(),
    remark: trimToNull(data.remark),
    lines: (data.lines ?? []).map((line) => ({
      itemId: String(line.itemId ?? '').trim(),
      lotNo: trimToNull(line.lotNo),
      transferQty: (line.transferQty ?? '').trim(),
      remark: trimToNull(line.remark)
    }))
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

export async function listStockTransfers(query: StockTransferQuery): Promise<PageResult<StockTransferVO>> {
  const response = await request({
    url: `${BASE_URL}/list`,
    method: 'get',
    params: {
      status: trimToUndefined(query.status),
      sourceLocationId: trimToUndefined(query.sourceLocationId),
      targetLocationId: trimToUndefined(query.targetLocationId),
      applicantId: trimToUndefined(query.applicantId),
      keyword: trimToUndefined(query.keyword),
      beginDate: toQueryDateTime(query.beginDate),
      endDate: toQueryDateTime(query.endDate),
      pageNum: query.pageNum,
      pageSize: query.pageSize
    }
  })
  return normalizePage<StockTransferVO>(unwrapResponse<unknown>(response))
}

export async function getStockTransfer(id: Id): Promise<StockTransferVO> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}`,
    method: 'get',
    params: {  }
  })
  return unwrapResponse<StockTransferVO>(response)
}

export async function getStockTransferActions(id: Id): Promise<StockTransferActionCode[]> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}/actions`,
    method: 'get',
    params: {  }
  })
  return normalizeRows<unknown>(unwrapResponse<unknown>(response)).filter(
    (item): item is StockTransferActionCode => typeof item === 'string'
  )
}

export async function createStockTransfer(data: StockTransferUpsertPayload): Promise<Id> {
  const response = await request({
    url: BASE_URL,
    method: 'post',
    data: buildUpsertBody(data),
    headers: idempotentHeaders()
  })
  return toId(unwrapResponse<unknown>(response))
}

export async function updateStockTransfer(id: Id, data: StockTransferUpsertPayload): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}`,
    method: 'put',
    data: buildUpsertBody(data),
    headers: idempotentHeaders()
  })
}

export function submitStockTransfer(id: Id): Promise<void> {
  return postAction(id, 'submit', {  })
}

export function approveStockTransfer(id: Id, comment?: string): Promise<void> {
  return postAction(id, 'approve', { comment })
}

export function rejectStockTransfer(id: Id, reason: string): Promise<void> {
  return postAction(id, 'reject', { reason })
}

export function shipStockTransfer(id: Id): Promise<void> {
  return postAction(id, 'ship', {  })
}

export async function receiveStockTransfer(
  id: Id,
  data: StockTransferReceivePayload
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/receive`,
    method: 'post',
    params: {  },
    data: {
      items: (data.items ?? []).map((item) => ({
        lineId: String(item.lineId ?? '').trim(),
        receivedQty: (item.receivedQty ?? '').trim(),
        remark: trimToNull(item.remark)
      }))
    },
    headers: idempotentHeaders()
  })
}

export function cancelStockTransfer(id: Id, reason: string): Promise<void> {
  return postAction(id, 'cancel', { reason })
}

export async function removeStockTransfer(id: Id): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}`,
    method: 'delete',
    params: {  },
    headers: idempotentHeaders()
  })
}
