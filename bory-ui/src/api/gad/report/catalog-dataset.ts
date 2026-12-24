import request from '@/utils/request'

import { normalizePage, unwrapResponse } from '@/utils/gad/common/response'
import type { PageResult } from '@/types/gad/common/api'
import type {
  ReportDatasetQuery,
  ReportDatasetStatusPayload,
  ReportDatasetUpsertPayload,
  ReportDatasetVO
} from '@/types/gad/report/catalog-dataset'

/**
 * GAD-11 报表数据集 API（`/gad/report/dataset`）。
 *
 * - 列表 `GET /list`、详情 `GET /{id}`；
 * - 新增 `POST` / 修改 `PUT /{id}`（仅 DRAFT 可修改，编码不可变更，版本 +1）；
 * - 状态变更 `POST /{id}/status`（DRAFT → ACTIVE/INACTIVE、ACTIVE ⇄ INACTIVE）；
 * - 写接口均生成新的 `Idempotency-Key`。
 */

const BASE_URL = '/gad/report/dataset'

function idPath(id: string | number): string {
  return encodeURIComponent(String(id))
}


function newIdempotencyKey(): string {
  const cryptoObj = (globalThis as { crypto?: Crypto }).crypto
  if (cryptoObj && typeof cryptoObj.randomUUID === 'function') {
    return cryptoObj.randomUUID()
  }
  return `gad-rpt-ds-${Date.now()}-${Math.random().toString(36).slice(2, 12)}`
}

function idempotentHeaders(): Record<string, string> {
  return { 'Idempotency-Key': newIdempotencyKey() }
}

function trimOrNull(value?: string | null): string | null {
  if (value === null || value === undefined) return null
  const text = value.trim()
  return text === '' ? null : text
}

function buildUpsertBody(payload: ReportDatasetUpsertPayload): Record<string, unknown> {
  return {
    scopeType: payload.scopeType,
    datasetCode: payload.datasetCode.trim(),
    datasetName: payload.datasetName.trim(),
    sourceDomain: payload.sourceDomain.trim(),
    datasetType: payload.datasetType,
    queryTemplate: trimOrNull(payload.queryTemplate),
    fieldConfig: payload.fieldConfig.trim(),
    filterConfig: trimOrNull(payload.filterConfig),
    permissionConfig: trimOrNull(payload.permissionConfig),
    refreshMode: payload.refreshMode ?? null,
    reason: trimOrNull(payload.reason)
  }
}

export async function listReportDatasets(
  query: ReportDatasetQuery
): Promise<PageResult<ReportDatasetVO>> {
  const response = await request({
    url: `${BASE_URL}/list`,
    method: 'get',
    params: {
      scopeType: query.scopeType || undefined,
      sourceDomain: query.sourceDomain?.trim() || undefined,
      datasetType: query.datasetType || undefined,
      refreshMode: query.refreshMode || undefined,
      datasetStatus: query.datasetStatus || undefined,
      keyword: query.keyword?.trim() || undefined,
      pageNum: query.pageNum,
      pageSize: query.pageSize
    }
  })
  return normalizePage<ReportDatasetVO>(unwrapResponse<unknown>(response))
}

export async function getReportDataset(
  id: string | number
): Promise<ReportDatasetVO> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}`,
    method: 'get',
    params: {  }
  })
  return unwrapResponse<ReportDatasetVO>(response)
}

export async function createReportDataset(payload: ReportDatasetUpsertPayload): Promise<string> {
  const response = await request({
    url: BASE_URL,
    method: 'post',
    data: buildUpsertBody(payload),
    headers: idempotentHeaders()
  })
  const created = unwrapResponse<string | number | null>(response)
  return created === null || created === undefined ? '' : String(created)
}

export async function updateReportDataset(
  id: string | number,
  payload: ReportDatasetUpsertPayload
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}`,
    method: 'put',
    data: buildUpsertBody(payload),
    headers: idempotentHeaders()
  })
}

export async function changeReportDatasetStatus(
  id: string | number,
  payload: ReportDatasetStatusPayload
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/status`,
    method: 'post',
    params: {  },
    data: {
      targetStatus: payload.targetStatus,
      reason: trimOrNull(payload.reason)
    },
    headers: idempotentHeaders()
  })
}
