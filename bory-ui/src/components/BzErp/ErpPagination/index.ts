export { default as ErpPagination } from './ErpPagination.vue'
export type {
  ErpPaginationChange,
  ErpPaginationEmits,
  ErpPaginationProps,
} from './ErpPagination.types.ts'
export {
  buildErpPageItems,
  normalizeErpPagination,
  type ErpPageItem,
  type NormalizedErpPagination,
} from './pagination.ts'
