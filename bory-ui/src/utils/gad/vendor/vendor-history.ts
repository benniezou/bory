import type {
  VendorHistoryItem,
  VendorHistoryRecord,
  VendorStatus,
  VendorStatusHistoryItem
} from '@/types/gad/vendor/vendor'

/**
 * 服务商历史记录映射（GAD-FE-04.4.7.5）。
 *
 * 后端 `VendorQueryController` 提供两个独立端点：
 * - `GET /gad/base/provider/{id}/operation-history`：操作历史（OPERATION 行）；
 * - `GET /gad/base/provider/{id}/status-history`：状态变更历史（STATUS 行）。
 *
 * 原始行结构是 `VendorHistoryVO`（见 `VendorHistoryRecord`），这里统一翻译成
 * 页面使用的展示模型并补齐状态中文名，组件不再各自写一套映射。
 */

const STATUS_NAMES: Record<VendorStatus, string> = {
  ACTIVE: '启用',
  SUSPENDED: '暂停',
  CLOSED: '已关闭'
}

export function vendorStatusName(status?: string | null): string {
  if (!status) return '新建'
  return STATUS_NAMES[status as VendorStatus] ?? status
}

/** 空串 / null / undefined 统一归一化为 undefined，避免展示层出现空白字段 */
function nonEmpty(value?: string | null): string | undefined {
  if (value === null || value === undefined) return undefined
  return value.trim() === '' ? undefined : value
}

/** 后端操作历史行 → 操作历史展示行 */
export function toVendorHistoryItem(
  record: VendorHistoryRecord
): VendorHistoryItem {
  const actionType =
    nonEmpty(record.actionCode) ?? nonEmpty(record.recordType) ?? ''
  return {
    id: record.id ?? '',
    actionType,
    actionLabel:
      nonEmpty(record.actionName) ??
      nonEmpty(record.description) ??
      actionType,
    operatorId: record.operatorId ?? '',
    operatorName: nonEmpty(record.operatorName),
    operatedAt: record.operatedAt ?? '',
    reason: nonEmpty(record.reason),
    beforeStatus: nonEmpty(record.fromStatus),
    afterStatus: nonEmpty(record.toStatus),
    remark: nonEmpty(record.description)
  }
}

/**
 * 后端状态历史行 → 状态历史展示行。
 *
 * - 状态中文名沿用 `vendorStatusName`；`fromStatus` 为空时显示「新建」（与页面口径一致）；
 * - `toStatus` 缺失时退回 `fromStatus`（保持原状态，不伪造新状态），两者都为空时显示「—」；
 * - `operatorId` 缺失归一化为空串，页面由 `GadRefLabel` 显示占位符。
 */
export function toVendorStatusHistoryItem(
  record: VendorHistoryRecord
): VendorStatusHistoryItem {
  const fromStatus = nonEmpty(record.fromStatus)
  const toStatus = nonEmpty(record.toStatus) ?? fromStatus ?? ''
  return {
    id: record.id ?? '',
    fromStatus,
    fromStatusName: vendorStatusName(fromStatus),
    toStatus,
    toStatusName: toStatus === '' ? '—' : vendorStatusName(toStatus),
    reason: nonEmpty(record.reason),
    operatorId: record.operatorId ?? '',
    operatorName: nonEmpty(record.operatorName),
    operatedAt: record.operatedAt ?? ''
  }
}
