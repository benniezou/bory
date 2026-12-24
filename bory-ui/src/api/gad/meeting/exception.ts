import request from '@/utils/request'

import { normalizePage, unwrapResponse } from '@/utils/gad/common/response'
import type { PageResult } from '@/types/gad/common/api'
import type {
  MeetingExceptionActionPayload,
  MeetingExceptionQuery,
  MeetingExceptionUpsertPayload,
  MeetingExceptionVO
} from '@/types/gad/meeting/exception'

/**
 * GAD-04 会议管理 - 会议现场异常 API（`MeetingExceptionController`，基路径 `/gad/meeting/exception`）。
 *
 * - 列表分页 `GET /list`、详情 `GET /{id}`；
 * - 新增 `POST /`、修改 `PUT /{id}`（）、指派 `POST /{id}/assign`、解决 `POST /{id}/resolve`、
 *   复核关闭 `POST /{id}/verify`（动作接口直接提交业务字段）；
 * - 所有写接口要求 Idempotency-Key，每次请求生成新 UUID；异常编号由后端自动发号，不提交 exceptionNo。
 */

const BASE_URL = '/gad/meeting/exception'

type Id = string | number

function idPath(id: Id): string {
  return encodeURIComponent(String(id))
}


function newIdempotencyKey(): string {
  const cryptoObj = (globalThis as { crypto?: Crypto }).crypto
  if (cryptoObj && typeof cryptoObj.randomUUID === 'function') {
    return cryptoObj.randomUUID()
  }
  return `gad-meeting-exception-${Date.now()}-${Math.random().toString(36).slice(2, 12)}`
}

function idempotentHeaders(): Record<string, string> {
  return { 'Idempotency-Key': newIdempotencyKey() }
}

function trimToNull(value?: string | null): string | null {
  if (value === null || value === undefined) return null
  const text = value.trim()
  return text === '' ? null : text
}

function optionalId(value?: Id | null): string | undefined {
  if (value === null || value === undefined) return undefined
  const text = String(value).trim()
  return text === '' ? undefined : text
}

function idOrNull(value?: Id | null): string | null {
  if (value === null || value === undefined) return null
  const text = String(value).trim()
  return text === '' ? null : text
}

function buildUpsertBody(payload: MeetingExceptionUpsertPayload): Record<string, unknown> {
  return {
    meetingId: idOrNull(payload.meetingId),
    exceptionType: payload.exceptionType?.trim() || null,
    severity: payload.severity?.trim() || null,
    description: trimToNull(payload.description),
    occurredAt: trimToNull(payload.occurredAt),
    reportedBy: idOrNull(payload.reportedBy),
    assignedTo: idOrNull(payload.assignedTo)
  }
}

function buildActionBody(payload: MeetingExceptionActionPayload): Record<string, unknown> {
  return {
    assignedTo: idOrNull(payload.assignedTo),
    resolution: trimToNull(payload.resolution),
    reason: trimToNull(payload.reason)
  }
}

export async function listMeetingExceptions(
  query: MeetingExceptionQuery
): Promise<PageResult<MeetingExceptionVO>> {
  const response = await request({
    url: `${BASE_URL}/list`,
    method: 'get',
    params: {
      meetingId: optionalId(query.meetingId),
      status: query.status?.trim() || undefined,
      severity: query.severity?.trim() || undefined,
      exceptionType: query.exceptionType?.trim() || undefined,
      assignedTo: optionalId(query.assignedTo),
      keyword: query.keyword?.trim() || undefined,
      pageNum: query.pageNum,
      pageSize: query.pageSize
    }
  })
  return normalizePage<MeetingExceptionVO>(unwrapResponse<unknown>(response))
}

export async function getMeetingException(id: Id): Promise<MeetingExceptionVO> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}`,
    method: 'get',
    params: {  }
  })
  return unwrapResponse<MeetingExceptionVO>(response)
}

export async function createMeetingException(
  payload: MeetingExceptionUpsertPayload
): Promise<string> {
  const response = await request({
    url: BASE_URL,
    method: 'post',
    data: buildUpsertBody(payload),
    headers: idempotentHeaders()
  })
  const created = unwrapResponse<Id | null>(response)
  return created === null || created === undefined ? '' : String(created)
}

export async function updateMeetingException(
  id: Id,
  payload: MeetingExceptionUpsertPayload
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}`,
    method: 'put',
    data: buildUpsertBody(payload),
    headers: idempotentHeaders()
  })
}

export async function assignMeetingException(
  id: Id,
  payload: MeetingExceptionActionPayload
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/assign`,
    method: 'post',
    params: {  },
    data: buildActionBody(payload),
    headers: idempotentHeaders()
  })
}

export async function resolveMeetingException(
  id: Id,
  payload: MeetingExceptionActionPayload
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/resolve`,
    method: 'post',
    params: {  },
    data: buildActionBody(payload),
    headers: idempotentHeaders()
  })
}

export async function verifyMeetingException(
  id: Id,
  payload: MeetingExceptionActionPayload
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/verify`,
    method: 'post',
    params: {  },
    data: buildActionBody(payload),
    headers: idempotentHeaders()
  })
}
