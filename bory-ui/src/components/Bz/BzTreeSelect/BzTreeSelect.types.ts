/**
 * BzTreeSelect · T-18
 * 与 BzSelect 的分工：select 是**扁平**选项；tree-select 承载**层级**数据，
 * 面板用 role="tree" + 缩进表达层级。
 *
 * 本薄壳刻意不做的事（避免与 el-tree-select 语义错位）：
 * · 不做展开/折叠动画与虚拟滚动（数据量与交互在 T-18 后续批次单独评审）
 * · 不做 `size`、不自建密度边界（随祖先 [data-bz-density] 继承）
 * · children 常显（按 depth 缩进），因此父节点自身也可被选中
 */
export type BzTreeValue = string | number

export interface BzTreeNode {
  value: BzTreeValue
  label: string
  children?: readonly BzTreeNode[]
  disabled?: boolean
}

export interface BzTreeSelectProps {
  /** 单选：值本身；多选：值数组；空：null 或 [] */
  modelValue?: string | number | readonly (string | number)[] | null
  data: readonly BzTreeNode[]
  multiple?: boolean
  clearable?: boolean
  disabled?: boolean
  placeholder?: string
  /** 数据为空时的文案 */
  emptyText?: string
}

/** 事件契约（唯一出口；组件内 defineEmits 必须引用本接口，不再内联副本） */
export interface BzTreeSelectEmits {
  (e: 'update:modelValue', value: BzTreeValue | BzTreeValue[] | null): void
  (e: 'change', value: BzTreeValue | BzTreeValue[] | null): void
}
