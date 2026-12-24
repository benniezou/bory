import request from '@/utils/request'

import { normalizePage, normalizeRows, unwrapResponse } from '@/utils/gad/common/response'
import type { PageResult } from '@/types/gad/common/api'
import type { SealHistoryVO } from '@/types/gad/affair/seal'
import type {
  SealApplicationActionPayload,
  SealApplicationDetailInputPayload,
  SealApplicationDetailVO,
  SealApplicationFilePayload,
  SealApplicationQuery,
  SealApplicationUpsertPayload,
  SealApplicationVO,
  SealUsageRecordVO
} from '@/types/gad/affair/seal-application'

/**
 * GAD-09 行政事务 - 用印申请 API（`/gad/affair/seal-application`，V2.1）。
 *
 * - 状态机：DRAFT → PENDING_USE → IN_USE → COMPLETED，可取消为 CANCELLED；
 * - 无审批/工作流接口，仅业务状态动作；
 * - 附件先走统一文件上传 `/api/common/v1/files/upload`（businessType=ADM_SEAL_APPLICATION(_DETAIL)），
 *   再由本模块绑定/解绑附件关系；
 * - 所有写接口强制校验 Idempotency-Key，每次调用生成新 UUID。
 */

const BASE_URL = '/gad/affair/seal-application'

type Id = string | number

function idPath(id: Id): string {
  return encodeURIComponent(String(id))
}

function newIdempotencyKey(): string {
  const cryptoObj = (globalThis as { crypto?: Crypto }).crypto
  if (cryptoObj && typeof cryptoObj.randomUUID === 'function') {
    return cryptoObj.randomUUID()
  }
  return `gad-af-sa-${Date.now()}-${Math.random().toString(36).slice(2, 12)}`
}

function idempotentHeaders(): Record<string, string> {
  return { 'Idempotency-Key': newIdempotencyKey() }
}

function trimToNull(value?: string | null): string | null {
  if (value === null || value === undefined) return null
  const text = value.trim()
  return text === '' ? null : text
}

function toSpaceDateTime(value?: string | null): string | undefined {
  const text = (value ?? '').trim()
  if (text === '') return undefined
  return text.replace('T', ' ').slice(0, 19)
}

function detailBody(item: SealApplicationDetailInputPayload): Record<string, unknown> {
  return {
    id: trimToNull(item.id),
    counterpartyName: item.counterpartyName.trim(),
    documentType: item.documentType.trim(),
    documentAmount: item.documentAmount === null || item.documentAmount === undefined || item.documentAmount === ''
      ? null
      : item.documentAmount,
    currencyCode: item.currencyCode.trim().toUpperCase(),
    startDate: trimToNull(item.startDate),
    contractTerm: item.contractTerm ?? null,
    contractTermUnit: trimToNull(item.contractTermUnit),
    expiryDate: trimToNull(item.expiryDate),
    expiryOverrideReason: trimToNull(item.expiryOverrideReason),
    documentFileId: trimToNull(item.documentFileId),
    documentFileRelationId: trimToNull(item.documentFileRelationId),
    remark: trimToNull(item.remark),
    sortOrder: item.sortOrder ?? null
  }
}

function upsertBody(data: SealApplicationUpsertPayload): Record<string, unknown> {
  return {
    sealId: data.sealId.trim(),
    applicantEmployeeId: data.applicantEmployeeId.trim(),
    useTime: toSpaceDateTime(data.useTime),
    reason: data.reason.trim(),
    remark: trimToNull(data.remark),
    details: data.details.map(detailBody)
  }
}

function actionBody(data?: SealApplicationActionPayload): Record<string, unknown> {
  return {
    reason: trimToNull(data?.reason),
    remark: trimToNull(data?.remark),
    applicationId: trimToNull(data?.applicationId),
    usageTime: toSpaceDateTime(data?.usageTime),
    operatorEmployeeId: trimToNull(data?.operatorEmployeeId),
    witnessEmployeeId: trimToNull(data?.witnessEmployeeId),
    actualDocumentCount: data?.actualDocumentCount ?? null,
    usageResult: trimToNull(data?.usageResult),
    usageFileId: trimToNull(data?.usageFileId),
    removeUsageFile: data?.removeUsageFile === true
  }
}

export async function listSealApplications(
  query: SealApplicationQuery
): Promise<PageResult<SealApplicationVO>> {
  const response = await request({
    url: `${BASE_URL}/list`,
    method: 'get',
    params: {
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      applicationStatus: query.applicationStatus?.trim() || undefined,
      sealId: query.sealId?.trim() || undefined,
      applicantEmployeeId: query.applicantEmployeeId?.trim() || undefined,
      departmentId: query.departmentId?.trim() || undefined,
      keyword: query.keyword?.trim() || undefined,
      useTimeFrom: toSpaceDateTime(query.useTimeFrom),
      useTimeTo: toSpaceDateTime(query.useTimeTo)
    }
  })
  return normalizePage<SealApplicationVO>(unwrapResponse<unknown>(response))
}

export async function getSealApplication(id: Id): Promise<SealApplicationDetailVO> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}`,
    method: 'get'
  })
  return unwrapResponse<SealApplicationDetailVO>(response)
}

export async function getSealApplicationHistory(id: Id): Promise<SealHistoryVO[]> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}/history`,
    method: 'get'
  })
  return normalizeRows<SealHistoryVO>(unwrapResponse<unknown>(response))
}

export async function listSealApplicationUsages(id: Id): Promise<SealUsageRecordVO[]> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}/usages`,
    method: 'get'
  })
  return normalizeRows<SealUsageRecordVO>(unwrapResponse<unknown>(response))
}

export async function createSealApplication(data: SealApplicationUpsertPayload): Promise<string> {
  const response = await request({
    url: BASE_URL,
    method: 'post',
    data: upsertBody(data),
    headers: idempotentHeaders()
  })
  return unwrapResponse<string>(response)
}

export async function updateSealApplication(
  id: Id,
  data: SealApplicationUpsertPayload
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}`,
    method: 'put',
    data: upsertBody(data),
    headers: idempotentHeaders()
  })
}

export async function registerSealApplication(
  id: Id,
  data?: SealApplicationActionPayload
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/register`,
    method: 'post',
    data: actionBody(data),
    headers: idempotentHeaders()
  })
}

export async function startSealApplicationUse(
  id: Id,
  data?: SealApplicationActionPayload
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/start-use`,
    method: 'post',
    data: actionBody(data),
    headers: idempotentHeaders()
  })
}

export async function completeSealApplicationUse(
  id: Id,
  data?: SealApplicationActionPayload
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/complete-use`,
    method: 'post',
    data: actionBody(data),
    headers: idempotentHeaders()
  })
}

export async function cancelSealApplication(
  id: Id,
  data?: SealApplicationActionPayload
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/cancel`,
    method: 'post',
    data: actionBody(data),
    headers: idempotentHeaders()
  })
}

export async function addSealApplicationFile(
  id: Id,
  data: SealApplicationFilePayload
): Promise<string> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}/files`,
    method: 'post',
    data: {
      fileId: data.fileId.trim(),
      fileCategory: trimToNull(data.fileCategory) ?? 'DOCUMENT',
      relationId: trimToNull(data.relationId)
    },
    headers: idempotentHeaders()
  })
  return unwrapResponse<string>(response)
}

export async function removeSealApplicationFile(id: Id, relationId: Id): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/files/${idPath(relationId)}`,
    method: 'delete',
    headers: idempotentHeaders()
  })
}
