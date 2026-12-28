export const INV_COLUMN_WIDTH = {
  docNo: 168,
  type: 92,
  warehouse: 128,
  fromWarehouse: 128,
  toWarehouse: 128,
  date: 100,
  handler: 88,
  dept: 128,
  status: 104,
  qty: 108,
  sourceDocNo: 140,
  postedTime: 148,
  operation: 196,
  operationCount: 212,
  operationStock: 148,
  scope: 100,
  zone: 112,
  blind: 76,
  material: 132,
  materialName: 148,
  spec: 112,
  stockWarehouse: 112,
  stockZone: 108,
  location: 120,
  lotNo: 124,
  stockStatus: 104,
  uom: 80
} as const

export type InvStatusTone = 'draft' | 'pending' | 'info' | 'posted' | 'reversed' | 'muted'

const STATUS_TONE_MAP: Record<string, InvStatusTone> = {
  DRAFT: 'draft',
  PENDING: 'pending',
  PENDING_AUDIT: 'pending',
  COUNTING: 'pending',
  IQC_PENDING: 'pending',
  QUALITY_HOLD: 'pending',
  AUDITED: 'info',
  DISPATCHED: 'info',
  POSTED: 'posted',
  COMPLETED: 'posted',
  AVAILABLE: 'posted',
  NORMAL: 'posted',
  REVERSED: 'reversed',
  FROZEN: 'reversed',
  BLOCKED: 'reversed',
  CANCELED: 'muted',
  CANCELLED: 'muted',
  SCRAPPED: 'muted'
}

const STATUS_LABEL_MAP: Record<string, string> = {
  DRAFT: '草稿',
  PENDING: '待处理',
  PENDING_AUDIT: '待审核',
  COUNTING: '盘点中',
  AUDITED: '已审核',
  POSTED: '已过账',
  COMPLETED: '已完成',
  REVERSED: '已红冲',
  CANCELLED: '已作废',
  CANCELED: '已作废',
  AVAILABLE: '可用',
  IQC_PENDING: '待检',
  QUALITY_HOLD: '质量冻结',
  FROZEN: '冻结',
  RESERVED: '已预占'
}

export function formatInvQty(value?: number | string | null): string {
  if (value === null || value === undefined || value === '') return '0.000'
  const numeric = Number(value)
  return Number.isFinite(numeric) ? numeric.toFixed(3) : '0.000'
}

export function invStatusTone(status?: string | null): InvStatusTone {
  const key = String(status ?? '').trim().toUpperCase()
  return STATUS_TONE_MAP[key] || 'draft'
}

export function invStatusLabel(
  status?: string | null,
  options?: Array<{ value?: string | number; label?: string }>,
  fallback = '-'
): string {
  if (!status) return fallback
  const matched = options?.find((item) => String(item.value) === String(status))
  if (matched?.label) return String(matched.label)
  const key = String(status).trim().toUpperCase()
  return STATUS_LABEL_MAP[key] || String(status)
}

/**
 * 入库单过账请求号：与幂等键一一对应、重试稳定，并满足 inv_receipt.post_request_id varchar(64)。
 */
export function shortPostRequestId(idempotencyKey: string): string {
  const input = String(idempotencyKey ?? '')
  let h1 = 0x811c9dc5
  let h2 = 0x9e3779b1
  for (let i = 0; i < input.length; i += 1) {
    const code = input.charCodeAt(i)
    h1 ^= code
    h1 = Math.imul(h1, 0x01000193)
    h2 ^= code + i
    h2 = Math.imul(h2, 0x85ebca6b)
  }
  const hex = `${(h1 >>> 0).toString(16).padStart(8, '0')}${(h2 >>> 0).toString(16).padStart(8, '0')}`
  return `inv-${hex}`
}
