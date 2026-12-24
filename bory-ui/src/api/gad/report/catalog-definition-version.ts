import request from '@/utils/request'

import { normalizePage, unwrapResponse } from '@/utils/gad/common/response'
import type { PageResult } from '@/types/gad/common/api'
import type {
  ReportDefinitionVersionQuery,
  ReportDefinitionVersionVO
} from '@/types/gad/report/catalog-definition-version'

/**
 * GAD-11 报表版本历史 API（`/gad/report/definition-version`）。
 *
 * append-only 只读接口：`GET /list`（必须指定 reportId）与 `GET /{id}`。
 */

const BASE_URL = '/gad/report/definition-version'

function idPath(id: string | number): string {
  return encodeURIComponent(String(id))
}


function requireReportId(reportId?: string | number | null): string {
  const value = reportId === null || reportId === undefined ? '' : String(reportId).trim()
  if (value === '') {
    throw new Error('缺少报表定义ID，查询版本历史必须指定报表')
  }
  if (!/^[1-9]\d*$/.test(value)) {
    throw new Error('报表定义ID必须为正整数')
  }
  return value
}

function positiveIntOrUndefined(value?: string | null): number | undefined {
  const text = value === null || value === undefined ? '' : value.trim()
  if (text === '') return undefined
  if (!/^[1-9]\d*$/.test(text)) {
    throw new Error('版本号必须为正整数')
  }
  return Number(text)
}

export async function listReportDefinitionVersions(
  query: ReportDefinitionVersionQuery
): Promise<PageResult<ReportDefinitionVersionVO>> {
  const reportId = requireReportId(query.reportId)
  const versionNo = positiveIntOrUndefined(query.versionNo)
  const response = await request({
    url: `${BASE_URL}/list`,
    method: 'get',
    params: {
      reportId,
      versionNo,
      pageNum: query.pageNum,
      pageSize: query.pageSize
    }
  })
  return normalizePage<ReportDefinitionVersionVO>(unwrapResponse<unknown>(response))
}

export async function getReportDefinitionVersion(
  id: string | number
): Promise<ReportDefinitionVersionVO> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}`,
    method: 'get',
    params: {  }
  })
  return unwrapResponse<ReportDefinitionVersionVO>(response)
}
