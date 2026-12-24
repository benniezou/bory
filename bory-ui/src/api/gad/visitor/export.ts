import request from '@/utils/request'

import { normalizePage, unwrapResponse } from '@/utils/gad/common/response'
import type {
  Id,
  VisitorExportCreatePayload,
  VisitorExportPage,
  VisitorExportQueryParams,
  VisitorExportTaskVO
} from '@/types/gad/visitor/profile'

/**
 * GAD-05 访客档案导出 API（后端 `VisitorExportController`，基路径 `/gad/visitor/export`）。
 *
 * 契约要点：
 * - 仅白名单 8 个脱敏字段可导出（永不含证件号），exportType 固定 VISITOR；
 * - 导出任务同步生成结果快照 resultSnapshot（JSON 字符串），详情接口返回完整快照；
 * - 写接口带 Idempotency-Key 请求头。
 */

const BASE_URL = '/gad/visitor/export'

function idPath(id: Id): string {
  return encodeURIComponent(id)
}


function newIdempotencyKey(): string {
  const subtle = (globalThis as { crypto?: Crypto }).crypto
  if (subtle && typeof subtle.randomUUID === 'function') {
    return subtle.randomUUID()
  }
  return `gad-ve-${Date.now()}-${Math.random().toString(36).slice(2, 12)}`
}

function idempotentHeaders(): Record<string, string> {
  return { 'Idempotency-Key': newIdempotencyKey() }
}

/** 后端创建端点返回 Long，统一转 string 避免 JS 精度与类型口径不一致 */
function toId(value: Id | number | null | undefined): Id {
  return value === null || value === undefined ? '' : String(value)
}

export async function listExportTasks(query: VisitorExportQueryParams): Promise<VisitorExportPage> {
  const response = await request({
    url: `${BASE_URL}/list`,
    method: 'get',
    params: {
      exportStatus: query.exportStatus || undefined,
      pageNum: query.pageNum,
      pageSize: query.pageSize
    }
  })
  return normalizePage<VisitorExportTaskVO>(unwrapResponse<unknown>(response))
}

export async function getExportTask(id: Id): Promise<VisitorExportTaskVO> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}`,
    method: 'get',
    params: {  }
  })
  return unwrapResponse<VisitorExportTaskVO>(response)
}

export async function createExportTask(data: VisitorExportCreatePayload): Promise<Id> {
  const response = await request({
    url: BASE_URL,
    method: 'post',
    data: {
      exportType: data.exportType,
      querySnapshot: data.querySnapshot,
      fields: data.fields
    },
    headers: idempotentHeaders()
  })
  return toId(unwrapResponse<Id | number>(response))
}
