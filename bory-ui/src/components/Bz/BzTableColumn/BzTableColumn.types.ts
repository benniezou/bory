/**
 * BzTableColumn 类型契约（Layer 1 基础件 · 列定义，对外单一出口）
 * ---------------------------------------------------------------------
 * BzTableColumn 是无障碍渲染中性件：自身不产出 DOM、不产出类选择器、不抛事件，
 * 只在 setup 期向父级 BzTable 注册「列属性 + 作用域插槽」。因此本目录：
 *  · 无 BzTableColumnEmits（无事件即无幽灵事件面）；
 *  · 选择器登记表中 BzTableColumn 为空集合（门禁的「陈旧项」检查以实际样式产物为准）。
 * 字段集合来自用量普查（见 BzTable.types.ts 头部注释），未使用的 EP 能力
 * （filters / filter-multiple / sort-by / show-tooltip-when-overflow 等）不进入契约。
 */

/** 列类型特化（普查：selection 47 / expand 28 / index 25） */
export type BzTableColumnType = 'selection' | 'index' | 'expand'

/** 排序方向（与 BzTable 口径一致，独立声明避免反向依赖） */
export type BzTableColumnSortOrder = 'ascending' | 'descending'

/** 单元格 formatter 返回值：仅文本（VNode 走 #default 插槽，保持基础件轻量） */
export type BzTableCellFormat = string | number | null | undefined

export interface BzTableColumnProps {
  /** 数据字段名（支持 a.b 点路径），对齐 prop（用量 3044） */
  prop?: string
  /** 表头文案，对齐 label（用量 8244） */
  label?: string
  /** 特殊列类型，对齐 type（用量 99） */
  type?: BzTableColumnType
  /** 列宽（数字按 px），对齐 width（用量 6253） */
  width?: string | number
  /** 最小列宽（数字按 px），对齐 min-width（用量 1924） */
  minWidth?: string | number
  /** 固定列，对齐 fixed（用量 461）；true 等价 'left' */
  fixed?: boolean | 'left' | 'right'
  /** 可排序：true 本地排序，'custom' 仅抛事件（服务端排序） */
  sortable?: boolean | 'custom'
  /** 排序轮转序列，默认 ['ascending','descending'] 后回无 */
  sortOrders?: BzTableColumnSortOrder[]
  /** 单元格对齐，对齐 align（用量 3932） */
  align?: 'left' | 'center' | 'right'
  /** 表头对齐，缺省跟随 align */
  headerAlign?: 'left' | 'center' | 'right'
  /** 溢出省略 + title 提示，对齐 show-overflow-tooltip（用量 2182） */
  showOverflowTooltip?: boolean
  /** 单元格文本格式化（先于插槽） */
  formatter?: (row: Record<string, unknown>, column: BzTableColumnView, cellValue: unknown, index: number) => BzTableCellFormat
  /** 序号列基准：数字（从该值起算）或 (index)=>值 */
  index?: number | ((index: number) => string | number)
  /** 行是否可勾选（selection 列），对齐 selectable（用量 8） */
  selectable?: (row: Record<string, unknown>, index: number) => boolean
  /** 翻页保留选中（需 row-key），对齐 reserve-selection（用量 2） */
  reserveSelection?: boolean
  /** 单元格附加类，对齐 class-name（用量 75） */
  className?: string
  /** 表头附加类，对齐 label-class-name */
  labelClassName?: string
}

/** 列视图模型：暴露给 #default / #header 插槽与 summaryMethod 的稳定形状 */
export interface BzTableColumnView {
  uid: number
  prop: string
  label: string
  type?: BzTableColumnType
  fixed?: boolean | 'left' | 'right'
  align?: 'left' | 'center' | 'right'
}
