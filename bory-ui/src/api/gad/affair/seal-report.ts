import request from '@/utils/request'

import { normalizeRows, unwrapResponse } from '@/utils/gad/common/response'
import type { SealUsageRecordVO } from '@/types/gad/affair/seal-application'
import type {
  SealApplicationReportVO,
  SealArchiveReportVO,
  SealContractReportVO,
  SealCounterpartyReportVO,
  SealExpiryWarningVO,
  SealReportQuery,
  SealUsageReportVO
} from '@/types/gad/affair/seal-report'

/** GAD-09 行政事务 - 印章统计报表 API（SEAL-01..07，`/gad/affair/seal-report`）。 */

const BASE_URL = '/gad/affair/seal-report'

function reportParams(query: SealReportQuery): Record<string, unknown> {
  return {
    sealId: query.sealId?.trim() || undefined,
    departmentId: query.departmentId?.trim() || undefined,
    currencyCode: query.currencyCode?.trim() || undefined,
    fromDate: query.fromDate?.trim() || undefined,
    toDate: query.toDate?.trim() || undefined,
    warningDays: query.warningDays ?? undefined,
    asOfDate: query.asOfDate?.trim() || undefined
  }
}

async function fetchReport<T>(path: string, query: SealReportQuery): Promise<T[]> {
  const response = await request({
    url: `${BASE_URL}/${path}`,
    method: 'get',
    params: reportParams(query)
  })
  return normalizeRows<T>(unwrapResponse<unknown>(response))
}

/** SEAL-01 印章档案统计（按类型/状态）。 */
export function getSealArchiveReport(query: SealReportQuery = {}): Promise<SealArchiveReportVO[]> {
  return fetchReport<SealArchiveReportVO>('archive', query)
}

/** SEAL-02 印章使用统计（按印章/月份/部门）。 */
export function getSealUsageReport(query: SealReportQuery = {}): Promise<SealUsageReportVO[]> {
  return fetchReport<SealUsageReportVO>('usage', query)
}

/** SEAL-03 用印申请统计（按状态，零补齐）。 */
export function getSealApplicationReport(
  query: SealReportQuery = {}
): Promise<SealApplicationReportVO[]> {
  return fetchReport<SealApplicationReportVO>('application', query)
}

/** SEAL-04 合同金额统计（按币种/文件类型隔离汇总）。 */
export function getSealContractReport(query: SealReportQuery = {}): Promise<SealContractReportVO[]> {
  return fetchReport<SealContractReportVO>('contract', query)
}

/** SEAL-05 合同到期预警（已到期 / 即将到期）。 */
export function getSealExpiryWarningReport(
  query: SealReportQuery = {}
): Promise<SealExpiryWarningVO[]> {
  return fetchReport<SealExpiryWarningVO>('expiry-warning', query)
}

/** SEAL-06 对方公司统计（按对方/币种）。 */
export function getSealCounterpartyReport(
  query: SealReportQuery = {}
): Promise<SealCounterpartyReportVO[]> {
  return fetchReport<SealCounterpartyReportVO>('counterparty', query)
}

/** SEAL-07 印章使用明细（按印章完整使用历史）。 */
export function getSealUsageDetailReport(
  query: SealReportQuery = {}
): Promise<SealUsageRecordVO[]> {
  return fetchReport<SealUsageRecordVO>('usage-detail', query)
}
