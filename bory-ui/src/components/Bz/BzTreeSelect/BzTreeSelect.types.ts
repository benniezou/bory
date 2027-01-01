/**
 * BzTreeSelect · 批准动作③「选择器壳 + BzTree 面板」
 * ---------------------------------------------------------------------------
 * 与 BzSelect 的分工不变：select 承载**扁平**选项，tree-select 承载**层级**数据。
 * 变化在于层级数据的契约：本组件不再自持 `value/label` 固定字段的节点结构，
 * 而是复用 BzTree 的 `fields`（EP `:props` 同形）+ `nodeKey` 归一化底座。
 *
 * 为什么必须改（普查 49 处 / 40 文件实测）：
 *  · `:props` 49/49 —— 每一处都做了字段重映射（`{ label:'orgName', value:'id' }` 形态），
 *    旧壳只认固定 `value/label`，等于要求 49 个业务调用点先改数据形状，不可替代；
 *  · `node-key` 36、`value-key` 15 —— 取值键来源必须与 EP 同序；
 *  · `show-checkbox` / `check-strictly` / `default-expand-all` / `filterable` / `lazy` /
 *    `accordion` 均 0 处 —— 这些能力由 BzTree 底座提供并按 EP 规则接线，但不作为迁移前置。
 *
 * 取值键优先级（对齐 EP tree.ts）：`fields.value` > `nodeKey` > `valueKey` > `'value'`。
 * 可选性规则（对齐 EP onNodeClick）：未开复选框时，仅「叶子」或 `check-strictly` 下的
 * 任意节点可入值，点击不可选中的父节点行只展开——这与旧壳「父节点常显且可选中」不同，
 * 旧行为属与 EP 语义错位，本批予以纠正。
 *
 * 本薄壳刻意不做的事：
 *  · 不做 `size`、不自建密度边界（随祖先 [data-bz-density] 继承，与 BZ 全族一致）；
 *  · 不做 `filterable` 搜索框（0 调用点，且需要 select 侧输入态，另批裁决）；
 *  · 不做虚拟滚动（数据量口径由 BzTree 统一评审）。
 */
import type { BzTreeData, BzTreeFieldMap, BzTreeKey } from '../BzTree/BzTree.types.ts'

/** 旧扁平节点形状：作为 type 别名保留，可直接喂给新的 `data`（隐式索引签名可赋给 BzTreeData） */
export type BzTreeNode = {
  value: BzTreeKey
  label: string
  children?: readonly BzTreeNode[]
  disabled?: boolean
}

export type { BzTreeKey }

export interface BzTreeSelectProps {
  /** 单选：值本身；多选：值数组；空：null 或 [] */
  modelValue?: BzTreeKey | readonly BzTreeKey[] | null
  /** 层级数据，字段名由 `fields` / `nodeKey` 决定（EP `:data` 同形） */
  data: readonly BzTreeData[]
  /** EP `:props` 同形映射：label / children / disabled / value */
  fields?: BzTreeFieldMap
  /** EP `node-key`：取值键与树节点键 */
  nodeKey?: string
  /** EP select `value-key`：`nodeKey` 缺省时的取值键回退位 */
  valueKey?: string
  multiple?: boolean
  clearable?: boolean
  disabled?: boolean
  placeholder?: string
  /** 数据为空时的文案 */
  emptyText?: string
  /** EP `show-checkbox`；`multiple` 为真时自动开启 */
  showCheckbox?: boolean
  /** EP `check-strictly`：父子互不级联，父节点可独立入值 */
  checkStrictly?: boolean
  /** EP `default-expand-all` */
  defaultExpandAll?: boolean
  /** EP `default-expanded-keys`：本壳会自动并上「已选值的父链」 */
  defaultExpandedKeys?: readonly BzTreeKey[]
  /** EP `expand-on-click-node`：`check-strictly` 打开时按 EP 规则强制为 false */
  expandOnClickNode?: boolean
  /** EP `accordion`：同层互斥展开 */
  accordion?: boolean
  /** EP `lazy` + `load`：展开时异步挂子级 */
  lazy?: boolean
  load?: (data: BzTreeData, resolve: (children: BzTreeData[]) => void) => void
  ariaLabel?: string
}

/** 事件契约（唯一出口；组件内 defineEmits 必须引用本接口，禁止内联副本） */
export interface BzTreeSelectEmits {
  (e: 'update:modelValue', value: BzTreeKey | BzTreeKey[] | null): void
  (e: 'change', value: BzTreeKey | BzTreeKey[] | null): void
}
