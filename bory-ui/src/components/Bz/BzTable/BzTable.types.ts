/**
 * BzTable 类型契约（Layer 1 基础件，对外单一出口，不含实现）
 * ---------------------------------------------------------------------
 * 契约来源（bz-table 批次用量普查，主仓 src 目录全部 .vue 实测）：
 *  · el-table 属性：data 988 / border 898 / size 643 / v-loading 530 / empty-text 287 /
 *    row-key 225 / stripe 207 / max-height 94 / height 15 / highlight-current-row 14 /
 *    row-class-name 13 / tree-props 8 / default-expand-all 7 / show-summary 2 / summary-method 2 /
 *    default-sort 1
 *  · el-table 事件：selection-change 47 / row-dblclick 28 / row-click 17 / expand-change 4 /
 *    current-change 3 / sort-change 1
 *  · el-table-column 属性：label 8244 / width 6253 / align 3932 / prop 3044 /
 *    show-overflow-tooltip 2182 / min-width 1924 / fixed 461 / type 99（selection 47 /
 *    expand 28 / index 25）/ class-name 75 / selectable 8 / formatter 4 / sortable 3 /
 *    reserve-selection 2 / sort-orders 1
 *  · el-table-column 插槽：#default 5425 / #header 6
 * 刻意不做的字段（理由见报告）：lazy load（1 处）、filters（0）、tooltip 弹层本体
 * （Layer 2 组合 BzTooltip 解决）、size（D17：尺寸单轴由 data-bz-density 提供）。
 */
import type { InjectionKey, VNode } from 'vue'
import type { BzTableColumnProps, BzTableColumnView } from '../BzTableColumn/BzTableColumn.types.ts'

/** 业务行：ERP 现网行对象字段异构，基础件不做行形状约束（ErpDataTable Layer 2 再收） */
export type BzTableRow = Record<string, unknown>

/** 排序方向（与 EP 的 aria 口径一致：ascending / descending） */
export type BzTableSortOrder = 'ascending' | 'descending'

/** 当前排序状态；order 为 null 表示无排序 */
export interface BzTableSortState {
  prop: string | null
  order: BzTableSortOrder | null
}

/** row-key 取值：字段名或函数 */
export type BzTableRowKey = string | ((row: BzTableRow) => string | number)

/** 树形列配置（对齐 el-table tree-props） */
export interface BzTableTreeProps {
  children?: string
  hasChildren?: string
}

/** #default 作用域参数（对齐 EP { row, column, $index }） */
export interface BzTableColumnSlotScope {
  row: BzTableRow
  column: BzTableColumnView
  /** 渲染序号（树展开后的可见行序） */
  $index: number
}

/** 列组件向表格注册的记录（列组件 setup 期注册、卸载时注销） */
export interface BzTableColumnRecord {
  uid: number
  props: BzTableColumnProps
  slots: {
    default?: (scope: BzTableColumnSlotScope) => VNode[]
    header?: (scope: { column: BzTableColumnView, $index: number }) => VNode[]
  }
}

/** BzTable → BzTableColumn 的注入面（仅提供注册通道，不暴露表格内部状态） */
export interface BzTableColumnHost {
  register: (record: BzTableColumnRecord) => void
  unregister: (uid: number) => void
}

export const BZ_TABLE_INJECTION_KEY: InjectionKey<BzTableColumnHost> = Symbol('BzTableColumnHost')

export interface BzTableProps {
  /** 行数据，默认 [] */
  data?: BzTableRow[]
  /** 行唯一键：字段名或函数。reserve-selection / 树展开态 / DOM key 都依赖它 */
  rowKey?: BzTableRowKey
  /** 竖向边框（对齐 el-table border，用量 898） */
  border?: boolean
  /** 斑马纹（对齐 el-table stripe，用量 207） */
  stripe?: boolean
  /** 加载遮罩（替代 v-loading 指令，用量 530） */
  loading?: boolean
  /** 加载态可读文案，默认「加载中…」 */
  loadingText?: string
  /** 空态文案，默认「暂无数据」；#empty 插槽优先 */
  emptyText?: string
  /** 固定高度（数字按 px 处理）：产生内部滚动 + sticky 表头 */
  height?: string | number
  /** 最大高度（数字按 px 处理） */
  maxHeight?: string | number
  /** 高亮当前行（对齐 highlight-current-row，用量 14） */
  highlightCurrentRow?: boolean
  /** 行自定义类：字符串或 (row, rowIndex) => string */
  rowClassName?: string | ((row: BzTableRow, rowIndex: number) => string)
  /** 初始排序（对齐 default-sort） */
  defaultSort?: { prop: string, order: BzTableSortOrder }
  /** 树形字段名（对齐 tree-props，默认 children / hasChildren） */
  treeProps?: BzTableTreeProps
  /** 初始展开全部树节点（对齐 default-expand-all，仍可手动收起） */
  defaultExpandAll?: boolean
  /** 合计行（对齐 show-summary，简单求和；summaryMethod 优先） */
  showSummary?: boolean
  /** 合计行自定义（对齐 summary-method） */
  summaryMethod?: (args: { columns: BzTableColumnView[], rows: BzTableRow[] }) => string[]
}

export interface BzTableEmits {
  /** 选中行集合变化（含跨页保留的选中行），对齐 selection-change（用量 47） */
  (e: 'selection-change', rows: BzTableRow[]): void
  /** 行点击，对齐 row-click（用量 17）；column 可为 null（无列上下文时） */
  (e: 'row-click', row: BzTableRow, column: BzTableColumnView | null, event: MouseEvent): void
  /** 行双击，对齐 row-dblclick（用量 28） */
  (e: 'row-dblclick', row: BzTableRow, column: BzTableColumnView | null, event: MouseEvent): void
  /** 当前行变化（highlightCurrentRow 开启时），对齐 current-change（用量 3） */
  (e: 'current-change', currentRow: BzTableRow | null, oldRow: BzTableRow | null): void
  /** 排序变化，对齐 sort-change；order 为 null 表示回到默认 */
  (e: 'sort-change', state: BzTableSortState): void
  /** 展开行变化（type="expand"），对齐 expand-change（用量 4） */
  (e: 'expand-change', row: BzTableRow, expanded: boolean): void
}
