import request from '@/utils/request'

import { normalizePage, normalizeRows, unwrapResponse } from '@/utils/gad/common/response'
import type {
  Id,
  StockReturn,
  StockReturnActionCode,
  StockReturnPage,
  StockReturnQueryParams,
  StockReturnReviewInput,
  StockReturnUpsertPayload
} from '@/types/gad/purchase/stock-return'

/**
 * GAD-02.2.3 库存退库 API（后端 `SupplyReturnController`，基路径 `/gad/supply/return`）。
 *
 * 契约要点：
 * - 本线只创建 STOCK_RETURN；ACCEPTANCE_RETURN 属到货验收线，只读展示；
 * - 双状态动作独立端点：submit → review（入库检查，检查段数量在此写入）→ confirm（过账）；
 * - 写接口带 `Idempotency-Key`；按钮显隐只认后端 `availableActions`。
 */

const BASE_URL = '/gad/supply/return'

function idPath(id: Id): string {
  return encodeURIComponent(id)
}


function newIdempotencyKey(): string {
  const subtle = (globalThis as { crypto?: Crypto }).crypto
  if (subtle && typeof subtle.randomUUID === 'function') {
    return subtle.randomUUID()
  }
  return `gad-sr-${Date.now()}-${Math.random().toString(36).slice(2, 12)}`
}

function idempotentHeaders(): Record<string, string> {
  return { 'Idempotency-Key': newIdempotencyKey() }
}

// ---------------------------------------------------------------- 查询

export async function listStockReturns(query: StockReturnQueryParams): Promise<StockReturnPage> {
  const response = await request({
    url: `${BASE_URL}/list`,
    method: 'get',
    params: { ...query}
  })
  return normalizePage<StockReturn>(unwrapResponse<unknown>(response))
}

export async function getStockReturn(id: Id): Promise<StockReturn> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}`,
    method: 'get',
    params: {  }
  })
  return unwrapResponse<StockReturn>(response)
}

export async function getStockReturnActions(id: Id): Promise<StockReturnActionCode[]> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}/actions`,
    method: 'get',
    params: {  }
  })
  const rows = normalizeRows<unknown>(unwrapResponse<unknown>(response))
  return rows.filter((item): item is StockReturnActionCode => typeof item === 'string')
}

// ---------------------------------------------------------------- 单据维护

export async function createStockReturn(data: StockReturnUpsertPayload): Promise<Id> {
  const response = await request({
    url: BASE_URL,
    method: 'post',
    data: { ...data},
    headers: idempotentHeaders()
  })
  return unwrapResponse<Id>(response)
}

export async function updateStockReturn(id: Id, data: StockReturnUpsertPayload): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}`,
    method: 'put',
    data: { ...data},
    headers: idempotentHeaders()
  })
}

// ---------------------------------------------------------------- 状态动作

async function postAction(
  id: Id,
  action: string,
  params: { reason?: string }
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/${action}`,
    method: 'post',
    params: {
      ...(params.reason ? { reason: params.reason } : {})
    },
    headers: idempotentHeaders()
  })
}

export function submitStockReturn(id: Id): Promise<void> {
  return postAction(id, 'submit', {  })
}

/** 入库检查：body 为逐行检查结论，comment 走 query 参数 */
export async function reviewStockReturn(
  id: Id,
  lines: StockReturnReviewInput[],
  comment?: string
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/review`,
    method: 'post',
    params: {
      ...(comment ? { comment } : {})
    },
    data: lines,
    headers: idempotentHeaders()
  })
}

/** 库存确认过账：三分类回补 + 流水 + 原单行回写（单事务） */
export function confirmStockReturn(id: Id): Promise<void> {
  return postAction(id, 'confirm', {  })
}

export function cancelStockReturn(id: Id, reason: string): Promise<void> {
  return postAction(id, 'cancel', { reason })
}

export async function removeStockReturn(id: Id): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}`,
    method: 'delete',
    params: {  },
    headers: idempotentHeaders()
  })
}
