import request from '@/utils/request'

import { normalizePage, unwrapResponse } from '@/utils/gad/common/response'
import type {
  Id,
  VisitorDataAccessLogVO,
  VisitorDataAccessPage,
  VisitorDataAccessQueryParams
} from '@/types/gad/visitor/profile'

/**
 * GAD-05.1 敏感数据访问审计日志 API（后端 `VisitorDataAccessLogController`，只读）。
 *
 * 基路径 `/gad/visitor/data-access`，仅 `/list` 分页查询（）。
 */

const BASE_URL = '/gad/visitor/data-access'


export async function listDataAccessLogs(
  query: VisitorDataAccessQueryParams
): Promise<VisitorDataAccessPage> {
  const response = await request({
    url: `${BASE_URL}/list`,
    method: 'get',
    params: {
      ...query,
      visitorId: query.visitorId || undefined,
      dataType: query.dataType || undefined,
      accessAction: query.accessAction || undefined
    }
  })
  return normalizePage<VisitorDataAccessLogVO>(unwrapResponse<unknown>(response))
}
