export interface NormalizedErpPagination {
  total: number
  pageSize: number
  maxPage: number
  page: number
}

export type ErpPageItem = number | 'ellipsis-start' | 'ellipsis-end'

export function normalizeErpPagination(
  total: number,
  page: number,
  pageSize: number,
  fallbackPageSize = 10,
): NormalizedErpPagination {
  const safeTotal = Number.isFinite(total) ? Math.max(0, Math.floor(total)) : 0
  const fallback =
    Number.isFinite(fallbackPageSize) && fallbackPageSize >= 1
      ? Math.floor(fallbackPageSize)
      : 10
  const safePageSize =
    Number.isFinite(pageSize) && pageSize >= 1 ? Math.floor(pageSize) : fallback
  const maxPage = Math.max(1, Math.ceil(safeTotal / safePageSize))
  const requested = Number.isFinite(page) ? Math.floor(page) : 1
  const safePage = Math.min(Math.max(requested, 1), maxPage)
  return { total: safeTotal, pageSize: safePageSize, maxPage, page: safePage }
}

export function buildErpPageItems(page: number, maxPage: number): ErpPageItem[] {
  if (maxPage <= 7) {
    return Array.from({ length: maxPage }, (_, index) => index + 1)
  }
  let start = Math.max(2, page - 1)
  let end = Math.min(maxPage - 1, page + 1)
  if (page <= 4) {
    start = 2
    end = 5
  } else if (page >= maxPage - 3) {
    start = maxPage - 4
    end = maxPage - 1
  }
  const items: ErpPageItem[] = [1]
  if (start > 2) items.push('ellipsis-start')
  for (let index = start; index <= end; index += 1) items.push(index)
  if (end < maxPage - 1) items.push('ellipsis-end')
  items.push(maxPage)
  return items
}
