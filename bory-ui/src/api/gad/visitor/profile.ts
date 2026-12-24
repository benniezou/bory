import request from '@/utils/request'

import { normalizePage, normalizeRows, unwrapResponse } from '@/utils/gad/common/response'
import type {
  Id,
  VisitorContactUpdatePayload,
  VisitorContactUpsertPayload,
  VisitorIdentityVO,
  VisitorOrganizationContactVO,
  VisitorProfileDetailVO,
  VisitorProfileMergeBody,
  VisitorProfilePage,
  VisitorProfileQueryParams,
  VisitorProfileQuickCreatePayload,
  VisitorProfileUpdatePayload,
  VisitorProfileVO,
  VisitorQualificationUpdatePayload,
  VisitorQualificationUpsertPayload,
  VisitorQualificationVO,
  VisitorRevealBody
} from '@/types/gad/visitor/profile'

/**
 * GAD-05.1 访客档案 API（后端 `VisitorProfileController`，基路径 `/gad/visitor/profile`）。
 *
 * 契约要点：
 * - 列表与详情只返回掩码；明文手机号 / 证件号仅通过带 reason 的 reveal 端点获取并落访问审计；
 * - `POST /{id}/merge`、`DELETE /{id}`、`DELETE .../contacts|qualifications` 的
 *   version 均为 query 参数；编辑与资质/联系人修改走 body（含 version）；
 * - 写接口带 `Idempotency-Key` 请求头，每次动作生成新键，重放由服务端幂等表兜底。
 */

const BASE_URL = '/gad/visitor/profile'

function idPath(id: Id): string {
  return encodeURIComponent(id)
}


/** Idempotency-Key：浏览器原生 UUID v4，无则退化时间戳+随机串 */
function newIdempotencyKey(): string {
  const subtle = (globalThis as { crypto?: Crypto }).crypto
  if (subtle && typeof subtle.randomUUID === 'function') {
    return subtle.randomUUID()
  }
  return `gad-vp-${Date.now()}-${Math.random().toString(36).slice(2, 12)}`
}

function idempotentHeaders(): Record<string, string> {
  return { 'Idempotency-Key': newIdempotencyKey() }
}

/** 后端创建端点返回 Long，统一转 string 避免 JS 精度与类型口径不一致 */
function toId(value: Id | number | null | undefined): Id {
  return value === null || value === undefined ? '' : String(value)
}

// ---------------------------------------------------------------- 档案

export async function listVisitorProfiles(query: VisitorProfileQueryParams): Promise<VisitorProfilePage> {
  const response = await request({
    url: `${BASE_URL}/list`,
    method: 'get',
    params: { ...query}
  })
  return normalizePage<VisitorProfileVO>(unwrapResponse<unknown>(response))
}

export async function getVisitorProfile(id: Id): Promise<VisitorProfileDetailVO> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}`,
    method: 'get',
    params: {  }
  })
  return unwrapResponse<VisitorProfileDetailVO>(response)
}

export async function updateVisitorProfile(
  id: Id,
  data: VisitorProfileUpdatePayload
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}`,
    method: 'put',
    data: { ...data},
    headers: idempotentHeaders()
  })
}

/** 统一来访管理：快速新建访客档案 */
export async function quickCreateVisitorProfile(
  data: VisitorProfileQuickCreatePayload
): Promise<VisitorProfileVO> {
  const response = await request({
    url: `${BASE_URL}/quick-create`,
    method: 'post',
    data: { ...data },
    headers: idempotentHeaders()
  })
  return unwrapResponse<VisitorProfileVO>(response)
}

export async function mergeVisitorProfile(
  id: Id,
  params: { version: number; body: VisitorProfileMergeBody }
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/merge`,
    method: 'post',
    params: {
      version: params.version
    },
    data: params.body,
    headers: idempotentHeaders()
  })
}

export async function removeVisitorProfile(
  id: Id,
  params: { version: number }
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}`,
    method: 'delete',
    params: {
      version: params.version
    },
    headers: idempotentHeaders()
  })
}

// ---------------------------------------------------------------- 证件与明文 reveal

export async function listVisitorIdentities(id: Id): Promise<VisitorIdentityVO[]> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}/identities`,
    method: 'get',
    params: {  }
  })
  return normalizeRows<VisitorIdentityVO>(unwrapResponse<unknown>(response))
}

export async function revealVisitorIdentity(
  id: Id,
  identityId: Id,
  body: VisitorRevealBody
): Promise<string> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}/identities/${idPath(identityId)}/reveal`,
    method: 'post',
    data: { ...body},
    headers: idempotentHeaders()
  })
  return unwrapResponse<string>(response)
}

export async function revealVisitorMobile(id: Id, body: VisitorRevealBody): Promise<string> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}/mobile/reveal`,
    method: 'post',
    data: { ...body},
    headers: idempotentHeaders()
  })
  return unwrapResponse<string>(response)
}

// ---------------------------------------------------------------- 资质

export async function listVisitorQualifications(
  id: Id
): Promise<VisitorQualificationVO[]> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}/qualifications`,
    method: 'get',
    params: {  }
  })
  return normalizeRows<VisitorQualificationVO>(unwrapResponse<unknown>(response))
}

export async function createVisitorQualification(
  id: Id,
  data: VisitorQualificationUpsertPayload
): Promise<Id> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}/qualifications`,
    method: 'post',
    data: { ...data},
    headers: idempotentHeaders()
  })
  return toId(unwrapResponse<Id | number>(response))
}

export async function updateVisitorQualification(
  id: Id,
  qualificationId: Id,
  data: VisitorQualificationUpdatePayload
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/qualifications/${idPath(qualificationId)}`,
    method: 'put',
    data: { ...data},
    headers: idempotentHeaders()
  })
}

export async function removeVisitorQualification(
  id: Id,
  qualificationId: Id,
  params: { version: number }
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/qualifications/${idPath(qualificationId)}`,
    method: 'delete',
    params: {
      version: params.version
    },
    headers: idempotentHeaders()
  })
}

// ---------------------------------------------------------------- 单位联系人

export async function listVisitorContacts(
  id: Id
): Promise<VisitorOrganizationContactVO[]> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}/contacts`,
    method: 'get',
    params: {  }
  })
  return normalizeRows<VisitorOrganizationContactVO>(unwrapResponse<unknown>(response))
}

export async function createVisitorContact(id: Id, data: VisitorContactUpsertPayload): Promise<Id> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}/contacts`,
    method: 'post',
    data: { ...data},
    headers: idempotentHeaders()
  })
  return toId(unwrapResponse<Id | number>(response))
}

export async function updateVisitorContact(
  id: Id,
  contactId: Id,
  data: VisitorContactUpdatePayload
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/contacts/${idPath(contactId)}`,
    method: 'put',
    data: { ...data},
    headers: idempotentHeaders()
  })
}

export async function removeVisitorContact(
  id: Id,
  contactId: Id,
  params: { version: number }
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/contacts/${idPath(contactId)}`,
    method: 'delete',
    params: {
      version: params.version
    },
    headers: idempotentHeaders()
  })
}
