export interface ErpPaginationChange {
  page: number
  pageSize: number
}

export interface ErpPaginationProps {
  total: number
  page: number
  pageSize: number
  pageSizes?: number[]
  showTotal?: boolean
  showJumper?: boolean
  disabled?: boolean
  loading?: boolean
}

export interface ErpPaginationEmits {
  (e: 'update:page', value: number): void
  (e: 'update:pageSize', value: number): void
  (e: 'change', payload: ErpPaginationChange): void
}
