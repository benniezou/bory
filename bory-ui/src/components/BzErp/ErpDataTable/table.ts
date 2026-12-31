import type {
  ErpStatusTone,
  ErpTableColumn,
  ErpTableSort,
  ErpTableStatusDefinition,
} from './ErpDataTable.types.ts'

export interface ErpSortableEntry<T> {
  row: T
  sourceIndex: number
}

export function getErpRowKey<T>(
  row: T,
  rowKey: string,
  fallbackIndex: number,
): string | number {
  const value = (row as Record<string, unknown>)[rowKey]
  if (typeof value === 'string' || typeof value === 'number') return value
  return fallbackIndex
}

export function resolveErpCellValue<T>(row: T, column: ErpTableColumn<T>): unknown {
  const key = column.dataIndex ?? column.key
  return (row as Record<string, unknown>)[String(key)]
}

function groupIntegerDigits(integer: string): string {
  return integer.replace(/\B(?=(\d{3})+(?!\d))/g, ',')
}

function clampPrecision(precision: number): number {
  if (!Number.isFinite(precision)) return 0
  return Math.min(20, Math.max(0, Math.floor(precision)))
}

export function formatErpNumber(value: unknown, precision?: number): string {
  if (value === null || value === undefined || value === '') return '—'
  const numeric = Number(value)
  if (!Number.isFinite(numeric)) return String(value)
  if (precision === undefined) {
    const text = String(numeric)
    if (!text.includes('.')) {
      return groupIntegerDigits(text)
    }
    const [integer, fraction] = text.split('.')
    return `${groupIntegerDigits(integer)}.${fraction}`
  }
  const digits = clampPrecision(precision)
  const fixed = numeric.toFixed(digits)
  const [integer, fraction] = fixed.split('.')
  return fraction === undefined
    ? groupIntegerDigits(integer)
    : `${groupIntegerDigits(integer)}.${fraction}`
}

export function formatErpMoney(value: unknown, precision = 2): string {
  return formatErpNumber(value, precision)
}

function pad2(value: number): string {
  return String(value).padStart(2, '0')
}

function formatDateParts(date: Date): string {
  return `${date.getFullYear()}-${pad2(date.getMonth() + 1)}-${pad2(date.getDate())} ${pad2(date.getHours())}:${pad2(date.getMinutes())}:${pad2(date.getSeconds())}`
}

export function formatErpDate(value: unknown): string {
  if (value === null || value === undefined || value === '') return '—'
  if (value instanceof Date) {
    return Number.isNaN(value.getTime()) ? '—' : formatDateParts(value)
  }
  if (typeof value === 'number' && Number.isFinite(value)) {
    const date = new Date(value)
    return Number.isNaN(date.getTime()) ? String(value) : formatDateParts(date)
  }
  if (typeof value === 'string') {
    const dateOnly = /^(\d{4})-(\d{2})-(\d{2})$/.exec(value.trim())
    if (dateOnly) {
      const date = new Date(
        Number(dateOnly[1]),
        Number(dateOnly[2]) - 1,
        Number(dateOnly[3]),
      )
      return formatDateParts(date)
    }
    const parsed = new Date(value)
    return Number.isNaN(parsed.getTime()) ? value : formatDateParts(parsed)
  }
  return String(value)
}

export function resolveErpStatusCell(
  value: unknown,
  statusMap?: Record<string | number, ErpTableStatusDefinition>,
): ErpTableStatusDefinition {
  if (value === null || value === undefined || value === '') {
    return { label: '—', tone: 'neutral' }
  }
  if (statusMap) {
    for (const [key, definition] of Object.entries(statusMap)) {
      if (key === String(value)) {
        const tone: ErpStatusTone = definition.tone ?? 'neutral'
        return { label: definition.label, tone, icon: definition.icon }
      }
    }
  }
  return { label: String(value), tone: 'neutral' }
}

export function formatErpCellText<T>(
  value: unknown,
  column: ErpTableColumn<T>,
  row: T,
  rowIndex: number,
): string {
  if (column.formatter) {
    const formatted = column.formatter(value, row, column)
    return formatted === null || formatted === undefined ? '' : String(formatted)
  }
  switch (column.type) {
    case 'index':
      return String(rowIndex + 1)
    case 'number':
      return formatErpNumber(value, column.precision)
    case 'money':
      return formatErpMoney(value, column.precision ?? 2)
    case 'date':
      return formatErpDate(value)
    case 'status':
      return resolveErpStatusCell(value, column.statusMap).label
    case 'code':
    case 'text':
    default:
      return value === null || value === undefined || value === ''
        ? '—'
        : String(value)
  }
}

function compareValues(a: unknown, b: unknown, column: ErpTableColumn<unknown>): number {
  const emptyA = a === null || a === undefined || a === ''
  const emptyB = b === null || b === undefined || b === ''
  if (emptyA && emptyB) return 0
  if (emptyA) return 1
  if (emptyB) return -1
  if (column.type === 'number' || column.type === 'money') {
    const numA = Number(a)
    const numB = Number(b)
    if (Number.isFinite(numA) && Number.isFinite(numB)) {
      return numA === numB ? 0 : numA < numB ? -1 : 1
    }
  }
  if (column.type === 'date') {
    const dateA = a instanceof Date ? a.getTime() : new Date(a as string | number).getTime()
    const dateB = b instanceof Date ? b.getTime() : new Date(b as string | number).getTime()
    if (Number.isFinite(dateA) && Number.isFinite(dateB)) {
      return dateA === dateB ? 0 : dateA < dateB ? -1 : 1
    }
  }
  const textA = String(a)
  const textB = String(b)
  return textA.localeCompare(textB, 'zh-CN', { numeric: true, sensitivity: 'base' })
}

export function sortErpEntries<T>(
  entries: readonly ErpSortableEntry<T>[],
  columns: ErpTableColumn<T>[],
  sort: ErpTableSort | null,
): ErpSortableEntry<T>[] {
  const copy = entries.map((entry) => ({ ...entry }))
  if (!sort || sort.order === null) return copy
  const column = columns.find((item) => item.key === sort.key)
  if (!column || column.sortable !== true) return copy
  const direction = sort.order === 'asc' ? 1 : -1
  copy.sort((left, right) => {
    const leftValue = resolveErpCellValue(left.row, column)
    const rightValue = resolveErpCellValue(right.row, column)
    const emptyLeft = leftValue === null || leftValue === undefined || leftValue === ''
    const emptyRight = rightValue === null || rightValue === undefined || rightValue === ''
    if (emptyLeft && emptyRight) return left.sourceIndex - right.sourceIndex
    if (emptyLeft) return 1
    if (emptyRight) return -1
    const compared = compareValues(leftValue, rightValue, column as ErpTableColumn<unknown>)
    if (compared === 0) return left.sourceIndex - right.sourceIndex
    return compared * direction
  })
  return copy
}

export function sortErpRows<T>(
  rows: readonly T[],
  columns: ErpTableColumn<T>[],
  sort: ErpTableSort | null,
): T[] {
  return sortErpEntries(
    rows.map((row, sourceIndex) => ({ row, sourceIndex })),
    columns,
    sort,
  ).map((entry) => entry.row)
}

export function nextErpSort(current: ErpTableSort | null, key: string): ErpTableSort {
  if (!current || current.key !== key || current.order === null) {
    return { key, order: 'asc' }
  }
  if (current.order === 'asc') return { key, order: 'desc' }
  return { key, order: null }
}
