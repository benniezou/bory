/** 对账差异明细（后端 ReconcileDiffItem record，Long 以字符串避免精度丢失） */
export interface ReconcileDiffItem {
  /** 差异类型：BALANCE_MISMATCH / REVERSAL_UNBALANCED / DUPLICATE_LEDGER / WAREHOUSE_ANOMALY */
  diffType: string
  sourceDocType?: string | null
  sourceDocId?: string | number | null
  materialId?: string | number | null
  /** 仓库站点主键；WAREHOUSE_ANOMALY 时保留原始值，可能为空、0 或 -1 */
  warehouseId?: string | number | null
  expectedQty?: string | number | null
  actualQty?: string | number | null
  diffQty?: string | number | null
  detail?: string | null
}

/** 单仓对账失败信息 */
export interface WarehouseReconcileError {
  warehouseId: string | number
  errorMessage: string
}

/** 库存台账对账报告快照（对应后端 ReconcileReport record） */
export interface ReconcileReport {
  batchId: string
  windowStart: string
  windowEnd: string
  executedAt: string
  totalWarehouses: number
  succeededWarehouses: number
  totalDiffCount: number
  completedWithoutErrors: boolean
  matched: boolean
  items: ReconcileDiffItem[]
  errors: WarehouseReconcileError[]
}

/** 对账审计详情（erp_reconcile_audit + 反序列化报告快照） */
export interface ReconcileAuditDetail {
  id: string | number
  /** 对账日期（Asia/Shanghai，yyyy-MM-dd） */
  reconcileDate: string
  /** 窗口类型：DAILY */
  windowType: string
  windowStart?: string | null
  windowEnd?: string | null
  /** RUNNING / SUCCESS / PARTIAL_FAILED / FAILED */
  status: string
  batchId?: string | null
  diffCount?: number | null
  matched?: boolean | null
  errorMessage?: string | null
  startedAt?: string | null
  finishedAt?: string | null
  /** 报告快照；尚未生成或快照损坏时为 null */
  report?: ReconcileReport | null
}

/** 单仓重算结果（沿用审计记录窗口只读重算） */
export interface WarehouseRecheckResult {
  reconcileDate: string
  warehouseId: string | number
  windowStart: string
  windowEnd: string
  itemCount: number
  matched: boolean
  items: ReconcileDiffItem[]
}
