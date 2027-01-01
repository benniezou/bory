<!--
  BzTreeSelect · 批准动作③「选择器壳 + BzTree 面板」
  · 壳只负责触发框、回显、浮层定位、可输入过滤与开关；层级渲染/展开/三态勾选/键盘全部由 BzTree 承担
  · 取值语义逐条对齐 EP el-tree-select（tree-select.vue + tree.ts 实测回读）：
      取值键优先级 fields.value > node-key > value-key > 'value'
      expand-on-click-node = !check-strictly && 用户值
      default-expanded-keys = 用户值 ∪ 已选值的父链
      未开复选框时仅「叶子 / check-strictly 任意节点」可入值，点父节点行只展开
      非严格多选只把叶子键写入 modelValue，且保留树上不存在的历史键（tree.mjs:109）
      非严格单选取子树第一个可用叶子，取消判定以**点击前的 modelValue** 为准（tree.mjs:116-119）
      change 只在值真的变化时发（tree.mjs:55-57），update:modelValue 无条件发
      filterable：默认判定 = 大小写不敏感 + 转义用户输入后编译正则（tree.mjs:88-92）；
                   data 变化后按当前查询重过滤（select.mjs:12-16）
  · 与 EP 的有意分歧（详见 types.ts 与契约用例，勿当等价实现读）：
      multiple 隐含 show-checkbox —— EP 无此推导，属 BZ 便利性
      check-strictly + 复选框时点击行不展开 —— EP tree.mjs:101 用原始 prop 仍会展开
  · 关闭条件：点击外部 / Esc / 单选点击可选节点后；三条路径均把焦点交还触发框
-->
<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, useAttrs, watch } from 'vue'
import { reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import { useBzFloating } from '../_internal/floating.ts'
import { nextBzId } from '../_internal/id.ts'
import { useBzFormItemContext } from '../_internal/formContext.ts'
import BzTree from '../BzTree/BzTree.vue'
import type {
  BzTreeCheckInfo,
  BzTreeData,
  BzTreeNodeView,
  BzTreeKey,
} from '../BzTree/BzTree.types.ts'
import type { BzTreeSelectEmits, BzTreeSelectProps } from './BzTreeSelect.types.ts'

defineOptions({ name: 'BzTreeSelect', inheritAttrs: false })

const props = withDefaults(defineProps<BzTreeSelectProps>(), {
  modelValue: null,
  multiple: false,
  clearable: false,
  disabled: false,
  placeholder: '请选择',
  emptyText: '暂无数据',
  showCheckbox: false,
  checkStrictly: false,
  defaultExpandAll: false,
  defaultExpandedKeys: undefined,
  expandOnClickNode: true,
  accordion: false,
  lazy: false,
  filterable: false,
  filterNodeMethod: undefined,
})

const emit = defineEmits<BzTreeSelectEmits>()

/** 禁用继承：props.disabled 与祖先 <BzForm disabled> / <BzFormItem> 上下文取并集（与 BzInput 同一权威） */
const formItem = useBzFormItemContext()
const effectiveDisabled = computed(() => props.disabled || (formItem?.disabled.value ?? false))

/** 文案关联：错误/提示（errorId + hintId）必须被 aria-describedby 引用，否则读屏读不到错在哪 */
const describedBy = computed(() => formItem?.describedBy.value)

/**
 * 名称/定位关联：combobox 不是 labelable 元素，`<label for>` 不产生可访问名称；
 * 挂到表单行里必须指到 labelId，并让 `<label for>` 能解析到真实元素。
 */
const controlId = formItem?.inputId ?? nextBzId('bz-tree-select')
const labelledBy = computed(() => (formItem?.hasLabel.value ? formItem.labelId : undefined))

const attrs = useAttrs()
const rootRef = ref<HTMLElement | null>(null)
const triggerRef = ref<HTMLElement | null>(null)
const panelRef = ref<HTMLElement | null>(null)
const searchInputRef = ref<HTMLInputElement | null>(null)
const treeRef = ref<InstanceType<typeof BzTree> | null>(null)
const open = ref(false)
/** EP filterable 的查询串（select.mjs 里对应 `select.states.inputValue`） */
const query = ref('')
const panelId = nextBzId('bz-tree-select-panel')

/** 字段归一：一份 valueField 同时喂给 BzTree 的 nodeKey 与 fields.value，避免双键源 */
const valueField = computed(() => props.fields?.value ?? props.nodeKey ?? props.valueKey ?? 'value')
const labelField = computed(() => props.fields?.label ?? 'label')
const childrenField = computed(() => props.fields?.children ?? 'children')
const disabledField = computed(() => props.fields?.disabled ?? 'disabled')

const treeFields = computed(() => ({
  label: labelField.value,
  children: childrenField.value,
  disabled: disabledField.value,
  value: valueField.value,
}))

function readKey(data: BzTreeData): BzTreeKey {
  return data[valueField.value] as BzTreeKey
}

function readLabel(data: BzTreeData): string {
  const raw = data[labelField.value]
  return raw === null || raw === undefined ? '' : String(raw)
}

function childrenOf(data: BzTreeData): BzTreeData[] {
  const raw = data[childrenField.value]
  return Array.isArray(raw) ? (raw as BzTreeData[]) : []
}

function isNodeDisabled(data: BzTreeData): boolean {
  return Boolean(data[disabledField.value])
}

/** 全量节点索引（不按展开态）：折叠时也要能回显标签、定位已选值的父链 */
const nodeIndex = computed(() => {
  const map = new Map<BzTreeKey, { parentKey: BzTreeKey | null; isLeaf: boolean }>()
  const walk = (nodes: BzTreeData[], parentKey: BzTreeKey | null): void => {
    for (const node of nodes) {
      const kids = childrenOf(node)
      map.set(readKey(node), { parentKey, isLeaf: kids.length === 0 })
      walk(kids, readKey(node))
    }
  }
  walk([...props.data], null)
  return map
})

const selectedKeys = computed<BzTreeKey[]>(() => {
  const value = props.modelValue
  if (value === null || value === undefined) return []
  if (Array.isArray(value)) return [...value]
  return [value as BzTreeKey]
})

/** 回显：从全量索引取标签，因此选中项处于折叠层级同样可见（优于 EP 需要 cacheData 的做法） */
const displayText = computed(() =>
  selectedKeys.value
    .map((key) => {
      const data = findData(key)
      return data ? readLabel(data) : ''
    })
    .filter((label) => label.length > 0)
    .join('，'),
)

const isPlaceholderVisible = computed(() => displayText.value.length === 0)

/**
 * 【BZ 侧便利性设计，非 EP 既有行为】`multiple` 隐含开启复选框。
 * 依据：EP `tree.mjs` 全包中 `showCheckbox` 只出现在 :12 / :95 / :96 / :104，都是直接读 prop，
 * 没有任何由 `multiple` 推导出 `showCheckbox` 的写法；EP 下 `multiple` 不配 `show-checkbox`
 * 拿不到复选框、实际不可多选。BZ 保留该便利性（否则 2 处 `multiple` 调用点迁移后无法勾选），
 * 已在契约用例中钉为**有意分歧**，不得再以「EP 行为」名义登记。
 */
const effectiveShowCheckbox = computed(() => props.showCheckbox || props.multiple)

/**
 * EP `tree.mjs:66-68`：传给树的 `expand-on-click-node` 取反为 `!checkStrictly && 用户值`。
 * 注意 EP `:101` 的 onNodeClick else 分支用的是**原始 prop**，故 `show-checkbox + check-strictly`
 * 下 EP 点击行仍会展开；BZ 只按取反值接线一次，不展开——同为有意分歧，见契约用例说明。
 */
const rowClickExpands = computed(() => !props.checkStrictly && props.expandOnClickNode)

/** EP：已展开键 = 用户值 ∪ 已选值的父链 */
const mergedExpandedKeys = computed<BzTreeKey[]>(() => {
  const keys = new Set<BzTreeKey>(props.defaultExpandedKeys ?? [])
  for (const key of selectedKeys.value) {
    let parent = nodeIndex.value.get(key)?.parentKey
    while (parent !== null && parent !== undefined) {
      if (keys.has(parent)) break
      keys.add(parent)
      parent = nodeIndex.value.get(parent)?.parentKey
    }
  }
  return [...keys]
})

const { style: panelStyle, update: updateFloating } = useBzFloating(triggerRef, panelRef, {
  placement: 'bottom',
  open,
})

function findData(key: BzTreeKey): BzTreeData | null {
  const stack: BzTreeData[] = [...props.data]
  while (stack.length > 0) {
    const node = stack.pop()!
    if (readKey(node) === key) return node
    stack.push(...childrenOf(node))
  }
  return null
}

/** EP getChildCheckedKeys：非严格单选取子树下第一个可用叶子 */
function firstEnabledLeaf(data: BzTreeData): BzTreeKey | null {
  const kids = childrenOf(data)
  if (kids.length === 0) return isNodeDisabled(data) ? null : readKey(data)
  for (const kid of kids) {
    const found = firstEnabledLeaf(kid)
    if (found !== null) return found
  }
  return null
}

/** EP `treeFind([data], d => value(d) === modelValue)`：判定 modelValue 是否落在该子树内（含自身） */
function hasKeyInSubtree(data: BzTreeData, target: unknown): boolean {
  if (readKey(data) === target) return true
  return childrenOf(data).some((kid) => hasKeyInSubtree(kid, target))
}

/** EP `utils/types.mjs isValidValue`：仅 undefined / null / '' 视为空 */
function isValidValue(value: unknown): boolean {
  return value !== undefined && value !== null && value !== ''
}

/* ------------------------------------------------------------------ 过滤 */

/**
 * EP `utils/strings.mjs` 的 `escapeStringRegexp`（fork 自 sindresorhus）。
 * 用户输入必须先转义再编译：直接把输入当正则既是语义差异也是注入面（`(` 会 SyntaxError）。
 */
function escapeRegExp(input: string): string {
  return input.replace(/[|\\{}()[\]^$+*?.]/g, '\\$&').replace(/-/g, '\\x2d')
}

/**
 * EP `tree.mjs:88-92` 默认过滤判定：自定义方法优先 → 空串放行 →
 * `new RegExp(escapeStringRegexp(value), 'i').test(label || '')`（大小写不敏感 + 转义）。
 * 始终传给 BzTree：查询串为空时 BzTree 在 `matchesFilter` 前段即放行，此处接线不产生副作用。
 */
function treeFilterMethod(q: string, data: BzTreeData, node: BzTreeNodeView): boolean {
  if (props.filterNodeMethod) return props.filterNodeMethod(q, data, node)
  if (!q) return true
  return new RegExp(escapeRegExp(q), 'i').test(readLabel(data) || '')
}

/** 把查询串下发给面板内的 BzTree（EP select.mjs:12-16 的 `tree.value?.filter(inputValue)`） */
function applyQuery(): void {
  treeRef.value?.filter(query.value)
}

/* ------------------------------------------------------------------ 取值 */

type TreeSelectValue = BzTreeKey | readonly BzTreeKey[] | null

/** 数组分支归一（不依赖 Array.isArray 对 readonly 数组的收窄行为，避免 strict 下类型抖动） */
function toKeyList(value: TreeSelectValue): readonly BzTreeKey[] | null {
  return Array.isArray(value) ? (value as readonly BzTreeKey[]) : null
}

/**
 * 浅层序列相等：modelValue 的合法形状是「键 / 键数组 / null」，无需深比较即可等价 EP isEqual。
 * null 与 undefined 视为同值（EP isEqual(null, undefined) 为 false，但本壳的 modelValue 默认即 null，
 * 归一后不会因为宿主写 undefined 而多发一次 change）。
 */
function isSameValue(left: TreeSelectValue, right: TreeSelectValue): boolean {
  const listLeft = toKeyList(left)
  const listRight = toKeyList(right)
  if (listLeft === null || listRight === null) {
    if (listLeft !== listRight) return false
    return (left ?? null) === (right ?? null)
  }
  if (listLeft.length !== listRight.length) return false
  return listLeft.every((item, index) => item === listRight[index])
}

/**
 * EP `tree.mjs:55-60`：`update()` 无条件发 `update:modelValue`，
 * `emitChange()` 仅在值与当前 modelValue 不等时发 `change`。缺守卫会造成「值没变也发 change」。
 * 入参保持与 `BzTreeSelectEmits` 同形（可变数组），不放宽事件契约类型。
 */
function emitValue(next: BzTreeKey | BzTreeKey[] | null): void {
  emit('update:modelValue', next)
  if (!isSameValue(props.modelValue, next)) emit('change', next)
}

/** 受控同步：BzTree 自持勾选态，modelValue 变化后把键集回灌（非严格模式由 BzTree 级联出半态） */
function syncCheckedKeys(): void {
  if (!open.value || !effectiveShowCheckbox.value) return
  treeRef.value?.setCheckedKeys(selectedKeys.value)
}

function toggleOpen(): void {
  if (effectiveDisabled.value) return
  // 再点触发框属「关闭」路径，必须走 closePanel 以复位查询（否则下次打开带着脏词）
  if (open.value) {
    closePanel()
    return
  }
  open.value = true
  void nextTick(() => {
    updateFloating()
    syncCheckedKeys()
    applyQuery()
    // EP filterable 打开即进入输入态；未开过滤时键盘仍归 BzTree 面板
    if (props.filterable) searchInputRef.value?.focus()
  })
}

function closePanel(): void {
  // 查询复位必须在关闭时做：面板是 v-if 重建的，但 query 由壳持有，不复位会让下次打开带着脏词
  query.value = ''
  treeRef.value?.filter('')
  open.value = false
}

/**
 * 关闭并把焦点交还触发框。单选入值与 Esc 两条路径都走这里，保证回焦一致
 * （面板 v-if 卸载后焦点会掉到 body，必须显式归还，否则键盘用户丢位置）。
 */
function closeAndRestoreFocus(): void {
  closePanel()
  triggerRef.value?.focus()
}

/** EP onNodeClick：复选框态下值由 @check 决定；否则仅 check-strictly 或叶子可入值，其余交给行点击展开 */
function onNodeClick(data: BzTreeData): void {
  if (effectiveShowCheckbox.value) return
  const key = readKey(data)
  const entry = nodeIndex.value.get(key)
  if (!entry) return
  if (props.checkStrictly || entry.isLeaf) {
    emitValue(key)
    closeAndRestoreFocus()
  }
}

/**
 * EP `tree.mjs:103-132 onCheck` 逐分支对齐：
 *  · :109 `multiple` 时保留「树上已不存在的历史键」——异步/过滤后的数据不应把 modelValue 洗掉；
 *  · :111 checkStrictly → multiple 取全量键；单选取「本次点击节点是否在勾选集内」；
 *  · :112-114 非严格 multiple → 只留叶子键（EP getChildCheckedKeys）并并上历史键；
 *  · :116-119 非严格单选 → 取子树内第一个可用叶子，**判定基准是点击前的 modelValue**
 *              （`firstLeafKey === modelValue` 或 `hasCheckedChild`）成立即置空，即「再点取消」。
 *              旧实现改用勾选后的树态判定，复现缺陷：已选 11 → 父节点半选 → 点父复选框，
 *              EP 置空，旧实现停在 [11] 且多发一次 change。
 */
function onCheck(data: BzTreeData, info: BzTreeCheckInfo): void {
  const key = readKey(data)
  const cachedKeys = props.multiple
    ? selectedKeys.value.filter(
        (item) => !nodeIndex.value.has(item) && !info.checkedKeys.includes(item),
      )
    : []
  if (props.checkStrictly) {
    if (props.multiple) {
      emitValue(cachedKeys.concat(info.checkedKeys))
    } else {
      const checkedKeys = cachedKeys.concat(info.checkedKeys)
      emitValue(checkedKeys.includes(key) ? key : null)
    }
    return
  }
  if (props.multiple) {
    const leafKeys = info.checkedKeys.filter((item) => nodeIndex.value.get(item)?.isLeaf === true)
    emitValue(cachedKeys.concat(leafKeys))
    return
  }
  const firstLeafKey = firstEnabledLeaf(data)
  const hasCheckedChild = isValidValue(props.modelValue) && hasKeyInSubtree(data, props.modelValue)
  emitValue(firstLeafKey === props.modelValue || hasCheckedChild ? null : firstLeafKey)
}

function clearSelection(event: MouseEvent): void {
  event.stopPropagation()
  if (effectiveDisabled.value) return
  emitValue(props.multiple ? [] : null)
  triggerRef.value?.focus()
}

/** 查询输入：EP 在输入变化后立即 `tree.filter(inputValue)`；浮层高度随过滤结果变化需重算定位 */
function onSearchInput(event: Event): void {
  query.value = (event.target as HTMLInputElement).value
  void nextTick(() => {
    applyQuery()
    updateFloating()
  })
}

/** 搜索框与树面板的键盘接力：方向键进树接管导航，Esc 关闭并回焦 */
function onSearchKeydown(event: KeyboardEvent): void {
  if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
    event.preventDefault()
    treeRef.value?.$el.focus()
    return
  }
  if (event.key === 'Escape') {
    event.preventDefault()
    closeAndRestoreFocus()
  }
}

/** 面板键盘归 BzTree（tabindex=0 + aria-activedescendant）；壳只补它没有的 Esc 与「方向键打开」 */
function onTriggerKeydown(event: KeyboardEvent): void {
  if (effectiveDisabled.value) return
  if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
    event.preventDefault()
    if (!open.value) {
      toggleOpen()
      // filterable 时 toggleOpen 已把光标送进查询框，不能再抢给树，否则输入框失去焦点
      if (!props.filterable) void nextTick(() => treeRef.value?.$el.focus())
    }
    return
  }
  if (event.key === 'Enter' || event.key === ' ') {
    if (!open.value) {
      event.preventDefault()
      toggleOpen()
      if (!props.filterable) void nextTick(() => treeRef.value?.$el.focus())
    }
    return
  }
  if (event.key === 'Escape' && open.value) {
    event.preventDefault()
    closeAndRestoreFocus()
  }
}

function isInside(node: Node | null): boolean {
  if (!node) return false
  return Boolean(panelRef.value?.contains(node) || triggerRef.value?.contains(node))
}

function onDocumentPointerDown(event: PointerEvent): void {
  if (isInside(event.target as Node | null)) return
  closePanel()
}

watch(open, (isPanelOpen: boolean) => {
  if (typeof document === 'undefined') return
  if (isPanelOpen) document.addEventListener('pointerdown', onDocumentPointerDown, true)
  else document.removeEventListener('pointerdown', onDocumentPointerDown, true)
})

/**
 * EP `select.mjs:12-16`：`data` 变化后在 flush:post 用当前输入值重新过滤
 * （BzTree 的 rows 是 computed 会随数据重建复算，这里再显式下发一次，与 EP 时序对齐）。
 */
watch([() => props.modelValue, () => props.data], () => {
  void nextTick(() => {
    syncCheckedKeys()
    if (props.filterable) applyQuery()
  })
})

onBeforeUnmount(() => {
  if (typeof document === 'undefined') return
  document.removeEventListener('pointerdown', onDocumentPointerDown, true)
})

// BZ-R02：挂载即上报（host 取本组件根，局部密度容器不被误报为「未初始化」）
onMounted(() => {
  reportBzDiagnostics({ host: rootRef.value })
})
</script>

<template>
  <div ref="rootRef" class="bz-tree-select" v-bind="attrs">
    <button
      ref="triggerRef"
      type="button"
      class="bz-tree-select__trigger"
      role="combobox"
      :id="controlId"
      :aria-labelledby="labelledBy"
      :aria-expanded="open"
      aria-haspopup="tree"
      :aria-controls="panelId"
      :aria-describedby="describedBy"
      :disabled="effectiveDisabled"
      @click="toggleOpen"
      @keydown="onTriggerKeydown"
    >
      <span v-if="isPlaceholderVisible" class="bz-tree-select__placeholder">{{ placeholder }}</span>
      <span v-else class="bz-tree-select__value">{{ displayText }}</span>
      <span
        v-if="clearable && !effectiveDisabled && !isPlaceholderVisible"
        class="bz-tree-select__clear"
        role="presentation"
        @click="clearSelection"
      >
        ×
      </span>
    </button>
    <Teleport to="body">
      <div
        v-if="open"
        :id="panelId"
        ref="panelRef"
        class="bz-tree-select__panel"
        :style="panelStyle"
        @keydown.esc="closeAndRestoreFocus"
      >
        <!--
          EP 的 filterable 输入框落在触发框本体（其触发框就是 el-input）；本壳触发框是
          <button>（input 嵌进 button 属非法 HTML），故查询框放面板头部，打开即聚焦。
          口径不变：输入 → BzTree.filter(query)，关闭即复位。
        -->
        <input
          v-if="filterable"
          ref="searchInputRef"
          class="bz-tree-select__search"
          type="text"
          :value="query"
          :placeholder="placeholder"
          :aria-label="ariaLabel ? `${ariaLabel}：过滤选项` : '过滤选项'"
          autocomplete="off"
          @input="onSearchInput"
          @keydown="onSearchKeydown"
        />
        <BzTree
          ref="treeRef"
          :data="data"
          :fields="treeFields"
          :node-key="valueField"
          :show-checkbox="effectiveShowCheckbox"
          :check-strictly="checkStrictly"
          :default-expand-all="defaultExpandAll"
          :default-expanded-keys="mergedExpandedKeys"
          :expand-on-click-node="rowClickExpands"
          :filter-node-method="treeFilterMethod"
          :accordion="accordion"
          :lazy="lazy"
          :load="load"
          :highlight-current="!multiple"
          :current-node-key="multiple ? null : (selectedKeys[0] ?? null)"
          :empty-text="emptyText"
          :aria-label="ariaLabel ?? placeholder"
          @node-click="onNodeClick"
          @check="onCheck"
        >
          <!--
            EP `tree.mjs:72-87 renderContent` 把 `slots.default({ node, data, store })` 交进树节点渲染。
            此处透传壳的默认插槽；插槽载荷是 BzTree 的 `{ node: 节点视图, data }`，
            不含 EP 的 `store`（BzTree 未对外暴露内部 store，普查唯一调用点
            `src/components/SiteSelector/index.vue` 只解构 `data`，口径够用）。
            不传插槽时必须整段缺席，否则 BzTree 的 `{{ label }}` 兜底会被空插槽吞掉。
          -->
          <template v-if="$slots.default" #default="scope">
            <slot v-bind="scope" />
          </template>
        </BzTree>
      </div>
    </Teleport>
  </div>
</template>

<style scoped>
.bz-tree-select {
  display: inline-flex;
  font-family: var(--bz-font-family-sans);
}

.bz-tree-select__trigger {
  display: inline-flex;
  align-items: center;
  gap: var(--bz-comp-control-gap);
  box-sizing: border-box;
  height: var(--bz-comp-control-height);
  padding: 0 var(--bz-comp-control-padding-x);
  border: var(--bz-border-width) solid var(--bz-comp-input-border);
  border-radius: var(--bz-comp-control-radius);
  background: var(--bz-comp-input-bg);
  color: var(--bz-comp-input-text);
  font-size: var(--bz-comp-control-font-size);
  line-height: var(--bz-line-height-tight);
  cursor: pointer;
  transition: border-color var(--bz-duration-fast) ease;
}

.bz-tree-select__trigger:focus-visible {
  outline: none;
  border-color: var(--bz-comp-focus-border-color);
  box-shadow: 0 0 0 var(--bz-comp-focus-ring-width) var(--bz-comp-focus-ring-color);
}

.bz-tree-select__trigger:disabled {
  cursor: var(--bz-comp-disable-cursor);
  opacity: var(--bz-comp-disabled-opacity);
}

.bz-tree-select__placeholder {
  color: var(--bz-comp-input-placeholder);
}

.bz-tree-select__value {
  max-width: calc(var(--bz-comp-control-height) * 8);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.bz-tree-select__clear {
  color: var(--bz-color-text-tertiary);
  cursor: pointer;
}

.bz-tree-select__clear:hover {
  color: var(--bz-comp-input-text);
}

.bz-tree-select__panel {
  box-sizing: border-box;
  min-width: calc(var(--bz-comp-control-height) * 6);
  max-height: calc(var(--bz-comp-control-height) * 8);
  overflow-y: auto;
  padding: var(--bz-space-inline-xs);
  border: var(--bz-border-width) solid var(--bz-comp-input-border);
  border-radius: var(--bz-comp-popper-radius);
  background: var(--bz-comp-panel-bg);
  box-shadow: var(--bz-comp-panel-elevation);
}

/* filterable 查询框：与触发框同密度同令牌，避免出现第二套输入控件视觉 */
.bz-tree-select__search {
  box-sizing: border-box;
  display: block;
  width: 100%;
  margin-bottom: var(--bz-space-inline-xs);
  padding: 0 var(--bz-comp-control-padding-x);
  height: var(--bz-comp-control-height);
  border: var(--bz-border-width) solid var(--bz-comp-input-border);
  border-radius: var(--bz-comp-control-radius);
  background: var(--bz-comp-input-bg);
  color: var(--bz-comp-input-text);
  font-family: inherit;
  font-size: var(--bz-comp-control-font-size);
  line-height: var(--bz-line-height-tight);
}

.bz-tree-select__search::placeholder {
  color: var(--bz-comp-input-placeholder);
}

.bz-tree-select__search:focus-visible {
  outline: none;
  border-color: var(--bz-comp-focus-border-color);
  box-shadow: 0 0 0 var(--bz-comp-focus-ring-width) var(--bz-comp-focus-ring-color);
}
</style>
