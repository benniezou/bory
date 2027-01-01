/**
 * BzTree · 对齐 EP `el-tree`（实测 18～22 例调用点）
 * ---------------------------------------------------------------------
 * 契约来源（普查证据见 BZ-COMP/tree-dropdown.md）：
 *  · `:props` 字段映射 → 本契约命名 `fields`（label/children/disabled/value 四键语义与 EP 一致，迁移为 1:1 改名）；
 *  · 命令式 API（业务在用）：setCheckedKeys / getCheckedKeys / getCheckedNodes / setCheckedNodes /
 *    getHalfCheckedKeys / setCurrentKey / getCurrentKey / filter —— 全部 defineExpose；
 *  · 事件对齐 EP：node-click / node-expand / node-collapse / check / current-change。
 *
 * 与 BzTreeSelect 的关系：本组件是层级数据契约的**底座**（节点归一化、三态勾选、
 * 展开集合、过滤、懒加载都在此实现）；BzTreeSelect 现持有自己的扁平 `BzTreeNode`
 * （value/label 固定字段），batch 2 建议改为「选择器壳 + BzTree 面板」复用本组件。
 *
 * 未覆盖 EP 能力（列理由）：
 *  · `@check-change`（逐节点级联风暴，业务 0 调用点，EP 官方也提示慎用）；
 *  · `draggable` 拖拽排序（业务 2 例且与右侧面板强耦合，属交互重构，另批裁决）；
 *  · `render-content`（被 #default 插槽覆盖）；
 *  · `indent` 数值 prop（被 --bz-comp-tree-indent 令牌取代，禁字面值 px）。
 */
export type BzTreeKey = string | number
export type BzTreeData = Record<string, unknown>

/** EP `:props` 同形映射：label / children / disabled / value 均取数据字段名 */
export interface BzTreeFieldMap {
  /** 显示字段，默认 'label' */
  label?: string
  /** 子级字段，默认 'children' */
  children?: string
  /** 禁用字段，默认 'disabled' */
  disabled?: string
  /** 值字段；缺省回退 nodeKey。EP 中 value 仅 el-tree-select 消费，BZ 统一支持 */
  value?: string
}

/** 节点视图（EP TreeNode 的高频字段子集：label / level / expanded / checked / indeterminate / disabled / isLeaf） */
export interface BzTreeNodeView {
  key: BzTreeKey
  label: string
  level: number
  expanded: boolean
  checked: boolean
  indeterminate: boolean
  disabled: boolean
  isLeaf: boolean
}

/** EP @check 第二参载荷同形 */
export interface BzTreeCheckInfo {
  checkedKeys: BzTreeKey[]
  checkedNodes: BzTreeData[]
  halfCheckedKeys: BzTreeKey[]
  halfCheckedNodes: BzTreeData[]
}

export interface BzTreeProps {
  data: readonly BzTreeData[]
  /** EP `:props` 的 BZ 命名（语义一致，迁移 1:1 改名） */
  fields?: BzTreeFieldMap
  /** 节点唯一键字段（EP node-key）。缺省时用内部路径键，命令式 API 仍可用 */
  nodeKey?: string
  showCheckbox?: boolean
  /** 父子严格模式：勾选不级联、不派生前态 */
  checkStrictly?: boolean
  defaultExpandAll?: boolean
  defaultExpandedKeys?: readonly BzTreeKey[]
  /** 仅高亮（aria-selected），默认 false 与 EP 一致 */
  highlightCurrent?: boolean
  /** EP `current-node-key`：初始当前节点（普查 2 例） */
  currentNodeKey?: BzTreeKey | null
  /** 手风琴：同层互斥展开 */
  accordion?: boolean
  /** 点击节点行即展开/收起，默认 true 与 EP 一致 */
  expandOnClickNode?: boolean
  /** 过滤判定：(query, data, node) => boolean */
  filterNodeMethod?: (query: string, data: BzTreeData, node: BzTreeNodeView) => boolean
  /** 懒加载：展开无子数据的节点时调用 load */
  lazy?: boolean
  load?: (data: BzTreeData, resolve: (children: BzTreeData[]) => void) => void
  disabled?: boolean
  emptyText?: string
  ariaLabel?: string
}

/** 事件契约（唯一出口；组件内 defineEmits 必须引用本接口，禁止内联副本） */
export interface BzTreeEmits {
  (e: 'node-click', data: BzTreeData, node: BzTreeNodeView): void
  (e: 'node-expand', data: BzTreeData, node: BzTreeNodeView): void
  (e: 'node-collapse', data: BzTreeData, node: BzTreeNodeView): void
  (e: 'check', data: BzTreeData, info: BzTreeCheckInfo): void
  (e: 'current-change', currentData: BzTreeData | null, oldData: BzTreeData | null): void
}
