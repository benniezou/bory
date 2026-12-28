import type { AjaxResult } from '@/types'
import request from '@/utils/request'
import type {
  ReconcileAuditDetail,
  WarehouseRecheckResult
} from '@/types/api/erp/inv/stock/reconcile'

/** 最新一期日对账审计详情（含报告快照） */
export function getLatestReconcileAudit(signal?: AbortSignal): Promise<AjaxResult<ReconcileAuditDetail | null>> {
  return request({
    url: '/inv/reconcile/latest',
    method: 'get',
    signal,
    silentErrorMessage: true
  })
}

/** 指定日期的日对账审计详情（无记录时 data 为空） */
export function getReconcileAuditByDate(reconcileDate: string, signal?: AbortSignal): Promise<AjaxResult<ReconcileAuditDetail | null>> {
  return request({
    url: '/inv/reconcile/audit',
    method: 'get',
    params: { reconcileDate },
    signal,
    silentErrorMessage: true
  })
}

/** 按审计记录窗口重算单个仓库差异（只读，不写审计、不触发告警） */
export function recheckReconcileWarehouse(
  reconcileDate: string,
  warehouseId: string | number,
  signal?: AbortSignal
): Promise<AjaxResult<WarehouseRecheckResult>> {
  return request({
    url: '/inv/reconcile/recheck',
    method: 'get',
    params: { reconcileDate, warehouseId },
    signal,
    silentErrorMessage: true
  })
}
