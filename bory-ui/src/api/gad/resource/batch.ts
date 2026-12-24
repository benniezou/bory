import request from '@/utils/request'

import { normalizePage, unwrapResponse } from '@/utils/gad/common/response'
import type { PageResult } from '@/types/gad/common/api'
import type { ResourceBatchQuery, ResourceBatchVO } from '@/types/gad/resource/batch'

/**
 * GAD-03 资源批次 API（`/gad/resource/batch`）。
 *
 * - 覆盖端点：GET /list、GET /{id}（只读查询，无写入动作）；
 */

const BASE_URL = '/gad/resource/batch'

type Id = string | number

function idPath(id: Id): string {
  return encodeURIComponent(String(id))
}

function trimText(value?: string | null): string | null {
  const text = (value ?? '').trim()
  return text === '' ? null : text
}

export async function listResourceBatches(query: ResourceBatchQuery): Promise<PageResult<ResourceBatchVO>> {
  const response = await request({
    url: `${BASE_URL}/list`,
    method: 'get',
    params: {
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      resourceId: trimText(query.resourceId) ?? undefined,
      keyword: trimText(query.keyword) ?? undefined
    }
  })
  return normalizePage<ResourceBatchVO>(unwrapResponse<unknown>(response))
}

export async function getResourceBatch(id: Id): Promise<ResourceBatchVO> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}`,
    method: 'get',
    params: {  }
  })
  return unwrapResponse<ResourceBatchVO>(response)
}
