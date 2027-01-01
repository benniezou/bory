/**
 * BzTreeSelect · 批准动作③「选择器壳 + BzTree 面板」
 * ---------------------------------------------------------------------------
 * 与 BzSelect 的分工不变：select 承载**扁平**选项，tree-select 承载**层级**数据。
 * 变化在于层级数据的契约：本组件不再自持 `value/label` 固定字段的节点结构，
 * 而是复用 BzTree 的 `fields`（EP `:props` 同形）+ `nodeKey` 归一化底座。
 *
 * 为什么必须改（限定 `<el-tree-select ...>` 标签内部口径，src/**.vue 实测 49 实例 / 40 文件）：
 *  · `:props` 49/49 —— 每一处都做了字段重映射（`{ label:'orgName', value:'id' }` 形态），
 *    旧壳只认固定 `value/label`，等于要求 49 个业务调用点先改数据形状，不可替代；
 *  · `node-key` 36、`value-key` 15、`v-model` 48 —— 取值键来源必须与 EP 同序；
 *  · `check-strictly` 49、`default-expand-all` 9、`filterable` 28、`multiple` 2、`#default` 1
 *    —— 均已在实现与契约用例中接线；
 *  · `show-checkbox` / `lazy` / `accordion` / `render-after-expand` / `cache-data` /
 *    `check-on-click-node` 实测 0 处 —— 由 BzTree 底座提供能力并按 EP 规则接线，但不作为迁移前置。
 *  （历史版本此处把 `check-strictly` / `default-expand-all` / `filterable` 登记为 0 处，属普查失实：
 *    那份数字混用了「全仓不限标签」口径，把 `el-tree` 与 `el-select` 的同名属性算了进去。
 *    迁移度量必须限定在 `<el-tree-select>` 标签内部。）
 *
 * 取值键优先级（对齐 EP tree.ts）：`fields.value` > `nodeKey` > `valueKey` > `'value'`。
 * 可选性规则（对齐 EP onNodeClick）：未开复选框时，仅「叶子」或 `check-strictly` 下的
 * 任意节点可入值，点击不可选中的父节点行只展开——这与旧壳「父节点常显且可选中」不同，
 * 旧行为属与 EP 语义错位，本批予以纠正。
 *
 * 与 EP 的**有意分歧**（不是遗漏，改动前请先读契约用例）：
 *  · `multiple` 隐含开启复选框：EP 全包 `showCheckbox` 只读 prop（tree.mjs :12/:95/:96/:104），
 *    无由 multiple 推导的写法；BZ 保留该便利性（EP 下 multiple 无复选框实际不可用），
 *    影响普查 2 处 `multiple` 调用点。
 *  · `check-strictly` + 复选框时点击行不展开：EP tree.mjs:101 的 else 分支用**原始** `expandOnClickNode`
 *    仍会展开，BZ 只按取反后的值接线一次，故不展开。
 *
 * 本薄壳刻意不做的事：
 *  · 不做 `size`、不自建密度边界（随祖先 [data-bz-density] 继承，与 BZ 全族一致）；
 *  · 不做虚拟滚动（数据量口径由 BzTree 统一评审）。
 */
import type {
  BzTreeData,
  BzTreeFieldMap,
  BzTreeNodeView,
  BzTreeKey,
} from '../BzTree/BzTree.types.ts'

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
  /** EP `show-checkbox`。注意：`multiple` 为真时 BZ 侧自动开启，属**便利性分歧**，非 EP 既有行为 */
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
  /**
   * EP `filterable`（普查 28 处调用点）：开启后可输入过滤树节点。
   * 结构分歧说明：EP 的触发框本体就是 `el-input`，输入直接落在触发框；
   * BZ 触发框是 `<button role="combobox">`（`<input>` 嵌进 button 属非法 HTML），
   * 故查询框渲染在面板头部，打开即聚焦，功能口径与 EP 一致。
   */
  filterable?: boolean
  /**
   * EP `filter-node-method`（tree.mjs:88-92）：`(query, data, node) => boolean`。
   * 缺省时用 EP 默认判定——大小写不敏感 + **对用户输入做正则转义**后测试标签；
   * 传入则完全接管（连同 `filterable` 一起使用才生效）。
   */
  filterNodeMethod?: (query: string, data: BzTreeData, node: BzTreeNodeView) => boolean
  ariaLabel?: string
}

/** 事件契约（唯一出口；组件内 defineEmits 必须引用本接口，禁止内联副本） */
export interface BzTreeSelectEmits {
  (e: 'update:modelValue', value: BzTreeKey | BzTreeKey[] | null): void
  /** EP tree.mjs:55-57：值与当前 modelValue 相等时**不发** change（update:modelValue 仍无条件发） */
  (e: 'change', value: BzTreeKey | BzTreeKey[] | null): void
}
