/** GAD-11 统计快照明细（gad_report_snapshot_data）类型契约，基路径 `/gad/report/snapshot-data`。 */

export interface ReportSnapshotDataQuery {
  pageNum: number
  pageSize: number
  snapshotBatchId?: string
  dimensionKey?: string
  currencyCode?: string
}

export interface ReportSnapshotDataItemPayload {
  dimensionKey: string
  dimensionSnapshot: string
  metricSnapshot: string
  currencyCode?: string | null
  originalAmount?: string | null
  baseCurrencyCode?: string | null
  baseAmount?: string | null
  exchangeRate?: string | null
}

export interface ReportSnapshotDataAppendPayload {
  snapshotBatchId: string
  reason?: string | null
  items: ReportSnapshotDataItemPayload[]
}

export interface ReportSnapshotDataVO {
  id: string
  snapshotBatchId: string | null
  dimensionKey: string | null
  dimensionSnapshot: string | null
  metricSnapshot: string | null
  currencyCode: string | null
  originalAmount: string | null
  baseCurrencyCode: string | null
  baseAmount: string | null
  exchangeRate: string | null
  createdAt: string | null
}

export const REPORT_SNAPSHOT_APPEND_MAX_ITEMS = 500
