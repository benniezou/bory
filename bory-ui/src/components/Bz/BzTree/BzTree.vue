<!--
  BzTree · el-tree 替代底座（普查证据见 BZ-COMP/tree-dropdown.md）
  · 平铺渲染可见行（role=treeitem + aria-level + 令牌缩进），EP 的懒渲染语义：折叠子孙不进 DOM
  · 三态勾选（全选/半选/未选）与 check-strictly 严格模式；命令式 API 全部 defineExpose
  · 键盘：↑↓ 移动、→ 展开/↓子、← 收起/↑父、Home/End、Enter 激活、Space 勾选（aria-activedescendant）
-->
<script setup lang="ts">
import { computed, onMounted, ref, useAttrs, watch } from 'vue'
import { reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import { nextBzId } from '../_internal/id.ts'
import BzCheckbox from '../BzCheckbox/BzCheckbox.vue'
import type {
  BzTreeCheckInfo,
  BzTreeData,
  BzTreeEmits,
  BzTreeKey,
  BzTreeNodeView,
  BzTreeProps,
} from './BzTree.types.ts'

defineOptions({ name: 'BzTree', inheritAttrs: false })

const props = withDefaults(defineProps<BzTreeProps>(), {
  fields: undefined,
  nodeKey: undefined,
  showCheckbox: false,
  checkStrictly: false,
  defaultExpandAll: false,
  defaultExpandedKeys: undefined,
  highlightCurrent: false,
  currentNodeKey: undefined,
  accordion: false,
  expandOnClickNode: true,
  filterNodeMethod: undefined,
  lazy: false,
  load: undefined,
  disabled: false,
  emptyText: '暂无数据',
  ariaLabel: undefined,
})

const emit = defineEmits<BzTreeEmits>()

const attrs = useAttrs()
const rootRef = ref<HTMLElement | null>(null)
const treeId = nextBzId('bz-tree')

interface InternalNode {
  key: BzTreeKey
  data: BzTreeData
  label: string
  level: number
  parent: InternalNode | null
  children: InternalNode[]
  disabled: boolean
  loaded: boolean
  loading: boolean
}

/* ---------------------------------------------------------------- 数据归一化 */

const labelField = computed(() => props.fields?.label ?? 'label')
const childrenField = computed(() => props.fields?.children ?? 'children')
const disabledField = computed(() => props.fields?.disabled ?? 'disabled')
const keyField = computed(() => props.nodeKey ?? props.fields?.value)

/** 树内部为普通对象（含 parent 回链，避免深层响应式代理循环引用），任何结构变化都 bump version */
let roots: InternalNode[] = []
const version = ref(0)
/** 懒加载回来的子数据：数据重建后仍按父 key 重新挂接 */
const lazyChildren = new Map<BzTreeKey, readonly BzTreeData[]>()
const loadedKeys = new Set<BzTreeKey>()

function buildNode(
  data: BzTreeData,
  level: number,
  parent: InternalNode | null,
  path: string,
  index: number,
): InternalNode {
  const rawKey = keyField.value === undefined ? undefined : data[keyField.value]
  const key: BzTreeKey =
    rawKey === undefined || rawKey === null ? `${path}-${index}` : (rawKey as BzTreeKey)
  const childRaw = Array.isArray(data[childrenField.value])
    ? (data[childrenField.value] as BzTreeData[])
    : []
  const extra = lazyChildren.get(key) ?? []
  const node: InternalNode = {
    key,
    data,
    label: String(data[labelField.value] ?? ''),
    level,
    parent,
    children: [],
    disabled: data[disabledField.value] === true,
    loaded: loadedKeys.has(key),
    loading: false,
  }
  node.children = [...childRaw, ...extra].map((child, i) =>
    buildNode(child, level + 1, node, String(key), i),
  )
  return node
}

function collectKeys(nodes: InternalNode[], out: InternalNode[]): void {
  for (const node of nodes) {
    out.push(node)
    collectKeys(node.children, out)
  }
}

let allNodes: InternalNode[] = []
let firstBuild = true

function rebuild(): void {
  roots = props.data.map((item, index) => buildNode(item, 1, null, 'bz-root', index))
  allNodes = []
  collectKeys(roots, allNodes)
  if (firstBuild || props.defaultExpandAll) {
    const expanded = new Set(expandedKeys.value)
    if (props.defaultExpandAll) {
      for (const node of allNodes) {
        if (node.children.length > 0 || (props.lazy && !node.loaded)) expanded.add(node.key)
      }
    }
    for (const key of props.defaultExpandedKeys ?? []) expanded.add(key)
    expandedKeys.value = expanded
  }
  if (firstBuild && props.currentNodeKey !== undefined && props.currentNodeKey !== null) {
    currentKey.value = props.currentNodeKey
  }
  // 数据重建后，失效键从勾选集里剔除（EP：状态随节点存活）
  const alive = new Set<BzTreeKey>(allNodes.map((node) => node.key))
  rawChecked.value = rawChecked.value.filter((key) => alive.has(key))
  expandedKeys.value = new Set([...expandedKeys.value].filter((key) => alive.has(key)))
  firstBuild = false
  version.value += 1
}

/* ---------------------------------------------------------------- 状态集合 */

const expandedKeys = ref<Set<BzTreeKey>>(new Set())
const rawChecked = ref<BzTreeKey[]>([])
const currentKey = ref<BzTreeKey | null>(null)
const filterQuery = ref('')
const activeIndex = ref(-1)

function findNode(key: BzTreeKey): InternalNode | undefined {
  return allNodes.find((node) => node.key === key)
}

/** 三态推导：严格模式 = 原样；非严格 = 子全选则父选中，部分选中则父 half */
const checkState = computed(() => {
  version.value
  const checked = new Set<BzTreeKey>()
  const half = new Set<BzTreeKey>()
  const raw = new Set(rawChecked.value)
  const evaluate = (node: InternalNode): { on: boolean; mixed: boolean } => {
    if (props.checkStrictly || node.children.length === 0) {
      const on = raw.has(node.key)
      if (on) checked.add(node.key)
      return { on, mixed: false }
    }
    const states = node.children.map(evaluate)
    const on = states.every((state) => state.on)
    const mixed = !on && states.some((state) => state.on || state.mixed)
    if (on) checked.add(node.key)
    if (mixed) half.add(node.key)
    return { on, mixed }
  }
  roots.forEach(evaluate)
  return { checked, half }
})

function viewOf(node: InternalNode): BzTreeNodeView {
  const isLeaf =
    node.children.length === 0 && (!props.lazy || node.loaded || node.loading)
  return {
    key: node.key,
    label: node.label,
    level: node.level,
    expanded: expandedKeys.value.has(node.key),
    checked: checkState.value.checked.has(node.key),
    indeterminate: checkState.value.half.has(node.key),
    disabled: node.disabled || props.disabled,
    isLeaf,
  }
}

/* ---------------------------------------------------------------- 行渲染 */

interface Row {
  node: InternalNode
  view: BzTreeNodeView
  id: string
  style: Record<string, string>
  hasToggle: boolean
}

function matchesFilter(node: InternalNode): boolean {
  const query = filterQuery.value
  if (query === '') return true
  if (props.filterNodeMethod) return props.filterNodeMethod(query, node.data, viewOf(node))
  return node.label.toLowerCase().includes(query.toLowerCase())
}

/** 过滤模式：命中节点连同祖先路径保留，且整条链按展开渲染（EP filter 语义） */
function hasMatchInSubtree(node: InternalNode): boolean {
  if (matchesFilter(node)) return true
  return node.children.some(hasMatchInSubtree)
}

const rows = computed<Row[]>(() => {
  version.value
  const filterMode = filterQuery.value !== ''
  const out: Row[] = []
  const walk = (nodes: InternalNode[]): void => {
    for (const node of nodes) {
      if (filterMode) {
        if (!hasMatchInSubtree(node)) continue
        out.push(toRow(node))
        walk(node.children)
        continue
      }
      out.push(toRow(node))
      if (expandedKeys.value.has(node.key)) walk(node.children)
    }
  }
  walk(roots)
  return out
})

function toRow(node: InternalNode): Row {
  const hasToggle = node.children.length > 0 || (props.lazy && !node.loaded)
  return {
    node,
    view: viewOf(node),
    id: `${treeId}-node-${String(node.key)}`,
    style: { paddingLeft: `calc(var(--bz-comp-tree-indent) * ${node.level - 1})` },
    hasToggle,
  }
}

const activeRowId = computed(() => rows.value[activeIndex.value]?.id)

/* ---------------------------------------------------------------- 交互 */

function isBlocked(node: InternalNode): boolean {
  return props.disabled || node.disabled
}

function setExpanded(key: BzTreeKey, on: boolean): void {
  const next = new Set(expandedKeys.value)
  if (on) next.add(key)
  else next.delete(key)
  expandedKeys.value = next
}

function loadChildren(node: InternalNode): void {
  if (node.loading || node.loaded || !props.load) return
  node.loading = true
  version.value += 1
  props.load(node.data, (children) => {
    node.loading = false
    lazyChildren.set(node.key, children ?? [])
    loadedKeys.add(node.key)
    rebuild()
    setExpanded(node.key, true)
    const view = viewOf(node)
    emit('node-expand', node.data, view)
  })
}

function toggleExpand(node: InternalNode): void {
  const pendingLazy = props.lazy && node.children.length === 0 && !node.loaded
  if (node.children.length === 0 && !pendingLazy) return
  if (expandedKeys.value.has(node.key)) {
    setExpanded(node.key, false)
    emit('node-collapse', node.data, viewOf(node))
    return
  }
  if (pendingLazy) {
    loadChildren(node)
    return
  }
  if (props.accordion) {
    const siblings = (node.parent ? node.parent.children : roots).filter(
      (sibling) => sibling.key !== node.key,
    )
    const next = new Set(expandedKeys.value)
    siblings.forEach((sibling) => next.delete(sibling.key))
    next.add(node.key)
    expandedKeys.value = next
  } else {
    setExpanded(node.key, true)
  }
  emit('node-expand', node.data, viewOf(node))
}

function setCurrent(key: BzTreeKey | null): void {
  if (currentKey.value === key) return
  const oldData = currentKey.value === null ? null : findNode(currentKey.value)?.data ?? null
  const newData = key === null ? null : findNode(key)?.data ?? null
  currentKey.value = key
  emit('current-change', newData, oldData)
}

function buildCheckInfo(): BzTreeCheckInfo {
  const { checked, half } = checkState.value
  const nodesOf = (keys: Set<BzTreeKey>): BzTreeData[] =>
    [...keys].map((key) => findNode(key)?.data).filter((data): data is BzTreeData => data !== undefined)
  return {
    checkedKeys: [...checked],
    checkedNodes: nodesOf(checked),
    halfCheckedKeys: [...half],
    halfCheckedNodes: nodesOf(half),
  }
}

function toggleCheck(node: InternalNode, on: boolean): void {
  if (isBlocked(node)) return
  const set = new Set(rawChecked.value)
  const keys: BzTreeKey[] = []
  if (!props.checkStrictly) {
    const stack = [node]
    while (stack.length > 0) {
      const current = stack.pop()!
      keys.push(current.key)
      stack.push(...current.children)
    }
  } else {
    keys.push(node.key)
  }
  keys.forEach((key) => (on ? set.add(key) : set.delete(key)))
  rawChecked.value = [...set]
  emit('check', node.data, buildCheckInfo())
}

function applyFilter(query: string): void {
  filterQuery.value = query
  activeIndex.value = -1
}

function activate(row: Row): void {
  if (isBlocked(row.node)) return
  if (props.highlightCurrent) setCurrent(row.node.key)
  if (props.expandOnClickNode) toggleExpand(row.node)
  emit('node-click', row.node.data, viewOf(row.node))
}

function onRowClick(row: Row): void {
  activate(row)
}

function onToggleClick(row: Row): void {
  if (isBlocked(row.node)) return
  toggleExpand(row.node)
}

/* ---------------------------------------------------------------- 键盘 */

function setActive(index: number): void {
  const total = rows.value.length
  if (total === 0) {
    activeIndex.value = -1
    return
  }
  activeIndex.value = Math.min(Math.max(index, 0), total - 1)
  const el = document.getElementById(rows.value[activeIndex.value].id)
  el?.scrollIntoView?.({ block: 'nearest' })
}

function parentIndexOf(index: number): number {
  const current = rows.value[index]
  if (!current?.node.parent) return index
  return rows.value.findIndex((row) => row.node.key === current.node.parent!.key)
}

function onTreeKeydown(event: KeyboardEvent): void {
  if (props.disabled) return
  const list = rows.value
  const current = list[activeIndex.value]
  switch (event.key) {
    case 'ArrowDown':
      event.preventDefault()
      setActive(activeIndex.value < 0 ? 0 : activeIndex.value + 1)
      break
    case 'ArrowUp':
      event.preventDefault()
      setActive(activeIndex.value < 0 ? list.length - 1 : activeIndex.value - 1)
      break
    case 'Home':
      event.preventDefault()
      setActive(0)
      break
    case 'End':
      event.preventDefault()
      setActive(list.length - 1)
      break
    case 'ArrowRight':
      event.preventDefault()
      if (!current) {
        setActive(0)
        break
      }
      if (current.view.isLeaf) break
      if (!current.view.expanded) toggleExpand(current.node)
      else setActive(activeIndex.value + 1)
      break
    case 'ArrowLeft':
      event.preventDefault()
      if (!current) break
      if (!current.view.isLeaf && current.view.expanded) toggleExpand(current.node)
      else {
        const parent = parentIndexOf(activeIndex.value)
        if (parent >= 0) setActive(parent)
      }
      break
    case 'Enter':
      event.preventDefault()
      if (current) activate(current)
      break
    case ' ':
      event.preventDefault()
      if (!current) break
      if (props.showCheckbox) toggleCheck(current.node, !current.view.checked)
      else activate(current)
      break
    default:
      break
  }
}

watch(
  () => props.data,
  () => rebuild(),
  { deep: true, immediate: true },
)

onMounted(() => {
  reportBzDiagnostics({ host: rootRef.value })
})

/* ---------------------------------------------------------------- 命令式 API（EP 对齐） */

function setCheckedKeys(keys: readonly BzTreeKey[]): void {
  const set = new Set<BzTreeKey>()
  for (const key of keys) {
    const node = findNode(key)
    if (!node) continue
    set.add(node.key)
    if (!props.checkStrictly) {
      const stack = [...node.children]
      while (stack.length > 0) {
        const current = stack.pop()!
        set.add(current.key)
        stack.push(...current.children)
      }
    }
  }
  rawChecked.value = [...set]
}

defineExpose({
  /** EP：setCheckedKeys —— 非严格模式下父键自动级联子孙 */
  setCheckedKeys,
  getCheckedKeys: (): BzTreeKey[] => [...checkState.value.checked],
  getCheckedNodes: (): BzTreeData[] =>
    [...checkState.value.checked].map((key) => findNode(key)?.data).filter(
      (data): data is BzTreeData => data !== undefined,
    ),
  getHalfCheckedKeys: (): BzTreeKey[] => [...checkState.value.half],
  /** EP：setCheckedNodes —— 以数据对象数组设定勾选（优先按 key 字段解析，回退引用相等） */
  setCheckedNodes: (nodes: readonly BzTreeData[]): void => {
    const field = keyField.value
    const keys = nodes
      .map((data) => {
        const rawKey = field === undefined ? undefined : data[field]
        if (rawKey !== undefined && rawKey !== null) return rawKey as BzTreeKey
        return allNodes.find((node) => node.data === data)?.key
      })
      .filter((key): key is BzTreeKey => key !== undefined)
    setCheckedKeys(keys)
  },
  setCurrentKey: (key: BzTreeKey | null): void => setCurrent(key),
  getCurrentKey: (): BzTreeKey | null => currentKey.value,
  /** EP：filter(query)，空串复位；判定走 filter-node-method */
  filter: (query: string): void => applyFilter(query),
})
</script>

<template>
  <div
    ref="rootRef"
    class="bz-tree"
    role="tree"
    tabindex="0"
    :aria-label="ariaLabel"
    :aria-activedescendant="activeRowId"
    v-bind="attrs"
    @keydown="onTreeKeydown"
  >
    <template v-if="rows.length > 0">
      <div
        v-for="row in rows"
        :id="row.id"
        :key="String(row.node.key)"
        class="bz-tree__node"
        :class="{
          'bz-tree__node--current': row.node.key === currentKey,
          'bz-tree__node--disabled': row.view.disabled,
        }"
        :style="row.style"
        role="treeitem"
        :data-bz-tree-key="String(row.node.key)"
        :aria-expanded="row.hasToggle ? (row.view.expanded ? 'true' : 'false') : undefined"
        :aria-selected="
          highlightCurrent ? (row.node.key === currentKey ? 'true' : 'false') : undefined
        "
        :aria-checked="
          showCheckbox
            ? row.view.indeterminate
              ? 'mixed'
              : row.view.checked
                ? 'true'
                : 'false'
            : undefined
        "
        :aria-level="row.node.level"
        :aria-disabled="row.view.disabled ? 'true' : undefined"
        @click="onRowClick(row)"
      >
        <span
          class="bz-tree__toggle"
          :class="{
            'bz-tree__toggle--open': row.view.expanded,
            'bz-tree__toggle--leaf': !row.hasToggle,
          }"
          :aria-hidden="row.hasToggle ? undefined : 'true'"
          @click.stop="onToggleClick(row)"
        />
        <BzCheckbox
          v-if="showCheckbox"
          :model-value="row.view.checked"
          :indeterminate="row.view.indeterminate"
          :disabled="row.view.disabled || disabled"
          @click.stop
          @update:model-value="toggleCheck(row.node, $event)"
        />
        <span class="bz-tree__content">
          <slot :node="row.view" :data="row.node.data">{{ row.node.label }}</slot>
        </span>
      </div>
    </template>
    <div v-else class="bz-tree__empty" role="presentation">
      <slot name="empty">{{ emptyText }}</slot>
    </div>
  </div>
</template>

<style scoped>
.bz-tree {
  display: flex;
  flex-direction: column;
  box-sizing: border-box;
  font-family: var(--bz-font-family-sans);
  font-size: var(--bz-comp-tree-font-size);
  color: var(--bz-comp-input-text);
  outline: none;
}

.bz-tree:focus-visible {
  outline: var(--bz-border-width) solid var(--bz-comp-focus-border-color);
  outline-offset: calc(var(--bz-border-width) * 2);
  box-shadow: 0 0 0 var(--bz-comp-focus-ring-width) var(--bz-comp-focus-ring-color);
  border-radius: var(--bz-radius-control);
}

.bz-tree__node {
  display: flex;
  align-items: center;
  gap: var(--bz-comp-control-gap);
  box-sizing: border-box;
  min-height: var(--bz-comp-tree-row-height);
  padding-inline-end: var(--bz-comp-control-padding-x);
  border-radius: var(--bz-radius-control);
  line-height: var(--bz-line-height-tight);
  font-variant-numeric: tabular-nums;
  cursor: pointer;
}

.bz-tree__node:hover {
  background: var(--bz-color-surface-hover);
}

.bz-tree__node--current {
  background: var(--bz-color-action-soft);
  color: var(--bz-color-action-primary);
}

.bz-tree__node--disabled {
  opacity: var(--bz-comp-disabled-opacity);
  cursor: var(--bz-comp-disable-cursor);
}

.bz-tree__toggle {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex: 0 0 auto;
  width: var(--bz-comp-icon-size);
  height: var(--bz-comp-icon-size);
  color: var(--bz-color-text-tertiary);
  font-size: var(--bz-font-size-xs);
  transition: transform var(--bz-duration-fast) ease;
}

.bz-tree__toggle::before {
  content: '▸';
  display: inline-block;
  line-height: var(--bz-line-height-tight);
  transition: transform var(--bz-duration-fast) ease;
}

.bz-tree__toggle--open::before {
  transform: rotate(90deg);
}

.bz-tree__toggle--leaf::before {
  content: '';
}

.bz-tree__toggle--leaf {
  visibility: hidden;
}

.bz-tree__content {
  flex: 1 1 auto;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.bz-tree__empty {
  padding: var(--bz-space-stack-sm) var(--bz-comp-control-padding-x);
  color: var(--bz-comp-input-placeholder);
  font-size: var(--bz-comp-tree-font-size);
}
</style>
