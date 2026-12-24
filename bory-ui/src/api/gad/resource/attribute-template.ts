import request from '@/utils/request'

import { normalizePage, unwrapResponse } from '@/utils/gad/common/response'
import type { PageResult } from '@/types/gad/common/api'
import type {
  AttributeTemplateQuery,
  AttributeTemplateStatusPayload,
  AttributeTemplateUpsertPayload,
  AttributeTemplateVO
} from '@/types/gad/resource/attribute-template'

/**
 * GAD-03 资源属性模板 API（`/gad/resource/attribute-template`）。
 *
 * - 覆盖端点：GET /list、GET /{id}、POST /、PUT /{id}、POST /{id}/status；
 * - 所有写接口声明 Idempotency-Key，每次请求生成新 UUID；
 * - 模板范围为 GROUP。
 */

const BASE_URL = '/gad/resource/attribute-template'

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
  return `gad-resource-attr-template-${Date.now()}-${Math.random().toString(36).slice(2, 12)}`
}

function idempotentHeaders(): Record<string, string> {
  return { 'Idempotency-Key': newIdempotencyKey() }
}

// ---------------------------------------------------------------- 查询

export async function listAttributeTemplates(
  query: AttributeTemplateQuery
): Promise<PageResult<AttributeTemplateVO>> {
  const response = await request({
    url: `${BASE_URL}/list`,
    method: 'get',
    params: {
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      scopeType: trimText(query.scopeType) ?? undefined,
      status: trimText(query.status) ?? undefined,
      keyword: trimText(query.keyword) ?? undefined
    }
  })
  return normalizePage<AttributeTemplateVO>(unwrapResponse<unknown>(response))
}

export async function getAttributeTemplate(id: Id): Promise<AttributeTemplateVO> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}`,
    method: 'get',
    params: {  }
  })
  return unwrapResponse<AttributeTemplateVO>(response)
}

// ---------------------------------------------------------------- 维护

export async function createAttributeTemplate(data: AttributeTemplateUpsertPayload): Promise<string> {
  const scopeType = data.scopeType
  const response = await request({
    url: BASE_URL,
    method: 'post',
    data: {
      templateCode: (data.templateCode ?? '').trim(),
      templateName: (data.templateName ?? '').trim(),
      scopeType,
      description: trimText(data.description)
    },
    headers: idempotentHeaders()
  })
  const created = unwrapResponse<string | number | null>(response)
  return created === null || created === undefined ? '' : String(created)
}

export async function updateAttributeTemplate(
  id: Id,
  data: AttributeTemplateUpsertPayload
): Promise<void> {
  const scopeType = data.scopeType
  await request({
    url: `${BASE_URL}/${idPath(id)}`,
    method: 'put',
    data: {
      templateCode: (data.templateCode ?? '').trim(),
      templateName: (data.templateName ?? '').trim(),
      scopeType,
      description: trimText(data.description)
    },
    headers: idempotentHeaders()
  })
}

export async function changeAttributeTemplateStatus(
  id: Id,
  data: AttributeTemplateStatusPayload
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/status`,
    method: 'post',
    params: {  },
    data: {
      targetStatus: data.targetStatus,
      changeReason: trimText(data.changeReason)
    },
    headers: idempotentHeaders()
  })
}
