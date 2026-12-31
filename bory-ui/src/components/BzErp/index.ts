/**
 * BZ ERP 组件统一出口（Layer 2 · 业务件）
 * 只组合 BZ 基础件与 --bz-* 令牌；不得引入 Element Plus 或旧 @/components/Erp。
 */
export { ErpStatus, BZ_STATUS_PROVIDER_KEY, provideBzStatusProvider, useBzStatusProvider } from './ErpStatus/index.ts'
export type { ErpStatusDefinition, ErpStatusProps, ErpStatusProvider } from './ErpStatus/index.ts'
export {
  DEFAULT_ERP_STATUS_REGISTRY,
  lookupDefaultErpStatus,
  resolveErpStatus,
  type ResolvedErpStatus,
} from './ErpStatus/index.ts'
export * from './ErpDictTag/index.ts'
export * from './ErpPagination/index.ts'
export * from './ErpDataTable/index.ts'
export * from './ErpQueryPanel/index.ts'
export * from './ErpUpload/index.ts'
