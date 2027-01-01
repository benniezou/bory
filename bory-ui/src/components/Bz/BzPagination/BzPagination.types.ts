/**
 * BzPagination · 类型契约（单源：props / emits / 事件载荷）
 * 与 BzPagination.vue 的 defineProps<BzPaginationProps>() / defineEmits<BzPaginationEmits>()
 * 由 tests/bz/public-api-contract.test.ts 门禁保证不漂移。
 */

/** change 事件载荷：受 D07 裁决采用对象形状（对齐 ErpPagination 的对象载荷风格，字段名对齐 EP 语义） */
export interface BzPaginationChange {
  currentPage: number
  pageSize: number
}

export interface BzPaginationProps {
  /** 数据总条数。与 pageCount 至少给一个（EP 同规则） */
  total?: number
  /** 总页数；与 total 同时给时本项优先（EP 语义） */
  pageCount?: number
  /** 页码按钮数量，默认 7；EP validator 要求 5~21 的奇数，BZ 对非法值做钳制+奇数化而非仅告警 */
  pagerCount?: number
  /** 当前页（受控，v-model:current-page） */
  currentPage?: number
  /** 每页条数（受控，v-model:page-size） */
  pageSize?: number
  /** 每页条数非受控初值（EP：缺省等价 10） */
  defaultPageSize?: number
  /** 当前页非受控初值（EP：缺省等价 1） */
  defaultCurrentPage?: number
  /** 每页条数候选，默认 [10,20,30,40,50,100]（EP 同值） */
  pageSizes?: number[]
  /** 布局，逗号分隔；'->' 之后的部件进入右移包装。EP 默认 prev, pager, next, jumper, ->, total */
  layout?: string
  /** 页码按钮带底色（EP background） */
  background?: boolean
  /** 整体禁用：所有交互零 emit */
  disabled?: boolean
  /** 仅一页时整体隐藏（EP hide-on-single-page） */
  hideOnSinglePage?: boolean
  /** prev 按钮文字（优先级高于内置箭头图标，EP prev-text） */
  prevText?: string
  /** next 按钮文字（EP next-text） */
  nextText?: string
}

export interface BzPaginationEmits {
  (e: 'update:current-page', value: number): void
  (e: 'update:page-size', value: number): void
  (e: 'size-change', value: number): void
  (e: 'current-change', value: number): void
  (e: 'change', payload: BzPaginationChange): void
  (e: 'prev-click', value: number): void
  (e: 'next-click', value: number): void
}
