export type ErpTableCellType =
  | 'text'
  | 'code'
  | 'number'
  | 'money'
  | 'date'
  | 'status'
  | 'index'

export type ErpStatusTone = 'neutral' | 'info' | 'success' | 'warning' | 'danger'

export interface ErpTableStatusDefinition {
  label: string
  tone: ErpStatusTone
  icon?: string
}

export interface ErpTableColumn<T = Record<string, unknown>> {
  key: string
  title: string
  dataIndex?: keyof T | string
  width?: number | string
  minWidth?: number | string
  align?: 'left' | 'center' | 'right'
  type?: ErpTableCellType
  sortable?: boolean | 'custom'
  formatter?: (value: unknown, row: T, column: ErpTableColumn<T>) => string
  statusMap?: Record<string | number, ErpTableStatusDefinition>
  precision?: number
}

export interface ErpTableSort {
  key: string
  order: 'asc' | 'desc' | null
}

export interface ErpDataTableProps<T = Record<string, unknown>> {
  data: T[]
  columns: ErpTableColumn<T>[]
  rowKey?: string
  loading?: boolean
  error?: string | null
  selectable?: boolean
  selectedRowKeys?: Array<string | number>
  rowSelectable?: (row: T) => boolean
  defaultSort?: ErpTableSort
  emptyText?: string
  errorText?: string
  retryText?: string
  loadingText?: string
  ariaLabel?: string
}

export interface ErpDataTableEmits<T = Record<string, unknown>> {
  (e: 'update:selectedRowKeys', keys: Array<string | number>): void
  (e: 'selection-change', keys: Array<string | number>, rows: T[]): void
  (e: 'sort-change', sort: ErpTableSort): void
  (e: 'row-click', row: T, index: number): void
  (e: 'retry'): void
}
