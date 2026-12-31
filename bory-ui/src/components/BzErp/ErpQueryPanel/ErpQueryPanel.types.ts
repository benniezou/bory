export type ErpQueryPanelColumns = 1 | 2 | 3 | 4

export interface ErpQueryPanelProps {
  loading?: boolean
  collapsible?: boolean
  defaultExpanded?: boolean
  columns?: ErpQueryPanelColumns
  title?: string
  searchText?: string
  resetText?: string
  advancedText?: string
}

export interface ErpQueryPanelEmits {
  (e: 'search'): void
  (e: 'reset'): void
  (e: 'expand-change', expanded: boolean): void
}
