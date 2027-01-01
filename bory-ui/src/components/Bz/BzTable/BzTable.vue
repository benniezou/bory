<!--
  BzTable · BZ 基础组件（Layer 1，真实现，不包壳 Element Plus）
  ---------------------------------------------------------------------
  定位：EP el-table 的基础件等价（对标快照：el-table 894 实例 / el-table-column 7567 实例）。
  契约由用量普查决定（BzTable.types.ts 头部），业务规则（分页联动、状态字典、错误重试等）
  属 Layer 2（ErpDataTable），本件不得携带。
  尺寸单轴：行高 / 内距 / 字号全部来自密度驱动的 --bz-comp-table-* 令牌（D17：无 size prop）。
  无障碍：真 <table> 语义；排序为原生 button + aria-sort 三态；空态/加载态有可读文案；
  sticky 表头与固定列不改变 DOM 顺序，焦点顺序不受影响。
-->
<script setup lang="ts">
import { computed, onMounted, provide, reactive, ref, watch } from 'vue'
import type { VNode } from 'vue'
import { reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import BzCheckbox from '../BzCheckbox/BzCheckbox.vue'
import BzEmpty from '../BzEmpty/BzEmpty.vue'
import { BZ_TABLE_INJECTION_KEY } from './BzTable.types.ts'
import type {
  BzTableColumnRecord,
  BzTableEmits,
  BzTableProps,
  BzTableRow,
  BzTableSortOrder,
  BzTableSortState,
} from './BzTable.types.ts'
import type {
  BzTableColumnProps,
  BzTableColumnView,
} from '../BzTableColumn/BzTableColumn.types.ts'

defineOptions({ name: 'BzTable', inheritAttrs: false })

const props = withDefaults(defineProps<BzTableProps>(), {
  data: () => [],
  rowKey: undefined,
  border: false,
  stripe: false,
  loading: false,
  loadingText: '加载中…',
  emptyText: '暂无数据',
  height: undefined,
  maxHeight: undefined,
  highlightCurrentRow: false,
  rowClassName: undefined,
  defaultSort: undefined,
  treeProps: undefined,
  defaultExpandAll: false,
  showSummary: false,
  summaryMethod: undefined,
})

const emit = defineEmits<BzTableEmits>()
const rootRef = ref<HTMLElement | null>(null)

/* ---------------- 列注册表（BzTableColumn setup 期写入） ---------------- */

const columnRecords = ref<BzTableColumnRecord[]>([])

provide(BZ_TABLE_INJECTION_KEY, {
  register: (record: BzTableColumnRecord) => {
    if (!columnRecords.value.includes(record)) columnRecords.value.push(record)
  },
  unregister: (uid: number) => {
    columnRecords.value = columnRecords.value.filter((r) => r.uid !== uid)
  },
})

interface DisplayColumn {
  uid: number
  record: BzTableColumnRecord
  prop: string
  label: string
  type?: BzTableColumnProps['type']
  fixed: 'left' | 'right' | null
  sortable: boolean | 'custom'
  sortOrders: BzTableSortOrder[]
  align?: 'left' | 'center' | 'right'
  headerAlign?: 'left' | 'center' | 'right'
  width?: string | number
  minWidth?: string | number
  showOverflowTooltip: boolean
  className: string
  labelClassName: string
  view: BzTableColumnView
}

const viewColumns = computed<DisplayColumn[]>(() =>
  columnRecords.value.map((record) => {
    const col = record.props
    const fixed: 'left' | 'right' | null =
      col.fixed === true || col.fixed === 'left' ? 'left' : col.fixed === 'right' ? 'right' : null
    const view: BzTableColumnView = {
      uid: record.uid,
      prop: col.prop ?? '',
      label: col.label ?? '',
      type: col.type,
      fixed: col.fixed,
      align: col.align,
    }
    return {
      uid: record.uid,
      record,
      prop: col.prop ?? '',
      label: col.label ?? '',
      type: col.type,
      fixed,
      sortable: col.sortable ?? false,
      sortOrders: col.sortOrders ?? ['ascending', 'descending'],
      align: col.align,
      headerAlign: col.headerAlign,
      width: col.width,
      minWidth: col.minWidth,
      showOverflowTooltip: col.showOverflowTooltip === true,
      className: col.className ?? '',
      labelClassName: col.labelClassName ?? '',
      view,
    }
  }),
)

/** 插槽透传件：把列组件捕获的作用域插槽 VNode 渲染进表格单元格 */
const BzTableSlotNodes = (slotProps: { nodes?: VNode[] }): VNode[] => slotProps.nodes ?? []

/* ---------------- 单元格取值 / 文本 ---------------- */

function resolveValue(row: BzTableRow, path: string): unknown {
  if (!path) return undefined
  if (!path.includes('.')) return row[path]
  return path.split('.').reduce<unknown>((acc, seg) => {
    if (acc !== null && typeof acc === 'object') return (acc as Record<string, unknown>)[seg]
    return undefined
  }, row)
}

function cellText(col: DisplayColumn, row: BzTableRow, displayIndex: number): string {
  if (col.type === 'index') {
    const base = col.record.props.index
    if (typeof base === 'function') return String(base(displayIndex))
    if (typeof base === 'number') return String(base + displayIndex)
    return String(displayIndex + 1)
  }
  const value = resolveValue(row, col.prop)
  if (col.record.props.formatter) {
    return String(col.record.props.formatter(row, col.view, value, displayIndex) ?? '')
  }
  if (value === null || value === undefined) return ''
  return String(value)
}

/* ---------------- 排序 ---------------- */

const sortState = ref<BzTableSortState>(
  props.defaultSort ? { ...props.defaultSort } : { prop: null, order: null },
)

function compareCell(a: unknown, b: unknown): number {
  const emptyA = a === null || a === undefined || a === ''
  const emptyB = b === null || b === undefined || b === ''
  if (emptyA && emptyB) return 0
  if (emptyA) return -1
  if (emptyB) return 1
  if (typeof a === 'number' && typeof b === 'number') return a - b
  return String(a).localeCompare(String(b), 'zh-Hans-CN', { numeric: true })
}

const sortedData = computed<BzTableRow[]>(() => {
  const st = sortState.value
  if (!st.order || !st.prop) return props.data
  const col = viewColumns.value.find((c) => c.prop === st.prop && c.sortable === true)
  if (!col) return props.data
  const dir = st.order === 'ascending' ? 1 : -1
  return [...props.data].sort(
    (a, b) => compareCell(resolveValue(a, col.prop), resolveValue(b, col.prop)) * dir,
  )
})

function ariaSort(col: DisplayColumn): 'none' | BzTableSortOrder | undefined {
  if (!col.sortable) return undefined
  if (sortState.value.prop === col.prop && sortState.value.order) return sortState.value.order
  return 'none'
}

function cycleSort(col: DisplayColumn): void {
  if (!col.sortable) return
  let next: BzTableSortOrder | null
  if (sortState.value.prop !== col.prop || !sortState.value.order) {
    next = col.sortOrders[0] ?? null
  } else {
    const idx = col.sortOrders.indexOf(sortState.value.order)
    next = idx >= 0 && idx + 1 < col.sortOrders.length ? col.sortOrders[idx + 1] : null
  }
  sortState.value = { prop: next ? col.prop : null, order: next }
  emit('sort-change', { ...sortState.value })
}

/* ---------------- 行展平（树形 + 展开行） ---------------- */

interface FlatRow {
  row: BzTableRow
  key: string
  level: number
  index: number
  hasChildren: boolean
}

const childrenKey = computed(() => props.treeProps?.children ?? 'children')
const expandState = reactive(new Map<string, boolean>())

function declaredKeyOf(row: BzTableRow): string | null {
  if (typeof props.rowKey === 'function') return String(props.rowKey(row))
  if (typeof props.rowKey === 'string') {
    const value = row[props.rowKey]
    return value === null || value === undefined ? null : String(value)
  }
  return null
}

function childrenOf(row: BzTableRow): BzTableRow[] {
  const kids = row[childrenKey.value]
  return Array.isArray(kids) ? (kids as BzTableRow[]) : []
}

function isExpanded(key: string): boolean {
  const explicit = expandState.get(key)
  return explicit === undefined ? props.defaultExpandAll : explicit
}

function flatten(list: BzTableRow[], level: number, parentKey: string): FlatRow[] {
  const out: FlatRow[] = []
  list.forEach((row, i) => {
    const declared = declaredKeyOf(row)
    const key = declared ?? (parentKey ? `${parentKey}/${i}` : String(i))
    const kids = childrenOf(row)
    out.push({ row, key, level, index: 0, hasChildren: kids.length > 0 })
    if (kids.length > 0 && isExpanded(key)) out.push(...flatten(kids, level + 1, key))
  })
  out.forEach((entry, seq) => {
    entry.index = seq
  })
  return out
}

const treeEnabled = computed(() => props.data.some((row) => childrenOf(row).length > 0))
const flatRows = computed<FlatRow[]>(() => flatten(sortedData.value, 0, ''))

/** 第一个普通数据列：树形展开按钮挂在其单元格内 */
const treeIconColumnUid = computed(() => viewColumns.value.find((c) => !c.type)?.uid ?? null)

/** type=expand 列（至多一列，对齐 EP 语义） */
const expandColumn = computed(() => viewColumns.value.find((c) => c.type === 'expand') ?? null)

function expandNodes(entry: FlatRow): VNode[] | undefined {
  const col = expandColumn.value
  if (!col) return undefined
  return col.record.slots.default?.({ row: entry.row, column: col.view, $index: entry.index })
}

function toggleTreeExpand(key: string): void {
  expandState.set(key, !isExpanded(key))
}

/* ---------------- type=expand 展开行 ---------------- */

const expandedRowKeys = reactive(new Set<string>())

function toggleExpandRow(entry: FlatRow): void {
  const next = !expandedRowKeys.has(entry.key)
  if (next) expandedRowKeys.add(entry.key)
  else expandedRowKeys.delete(entry.key)
  emit('expand-change', entry.row, next)
}

/* ---------------- 选中 ---------------- */

const selection = ref<BzTableRow[]>([])

const reserveActive = computed(
  () =>
    props.rowKey !== undefined &&
    viewColumns.value.some(
      (c) => c.type === 'selection' && c.record.props.reserveSelection === true,
    ),
)

function sameRow(a: BzTableRow, b: BzTableRow): boolean {
  const ka = declaredKeyOf(a)
  const kb = declaredKeyOf(b)
  if (ka !== null && kb !== null) return ka === kb
  return a === b
}

function isSelected(row: BzTableRow): boolean {
  return selection.value.some((r) => sameRow(r, row))
}

function rowSelectable(col: DisplayColumn, row: BzTableRow, index: number): boolean {
  const fn = col.record.props.selectable
  return fn ? fn(row, index) : true
}

function commitSelection(next: BzTableRow[]): void {
  selection.value = next
  emit('selection-change', [...next])
}

const selectableFlatRows = computed(() => {
  const col = viewColumns.value.find((c) => c.type === 'selection')
  if (!col) return []
  return flatRows.value.filter((entry) => rowSelectable(col, entry.row, entry.index))
})

const allSelected = computed(
  () =>
    selectableFlatRows.value.length > 0 &&
    selectableFlatRows.value.every((entry) => isSelected(entry.row)),
)
const someSelected = computed(() =>
  selectableFlatRows.value.some((entry) => isSelected(entry.row)),
)

function toggleAll(checked: boolean): void {
  const col = viewColumns.value.find((c) => c.type === 'selection')
  if (!col) return
  const targets = selectableFlatRows.value.map((entry) => entry.row)
  if (checked) {
    const merged = [...selection.value]
    for (const row of targets) if (!merged.some((r) => sameRow(r, row))) merged.push(row)
    commitSelection(merged)
  } else {
    commitSelection(selection.value.filter((r) => !targets.some((t) => sameRow(t, r))))
  }
}

function toggleRow(col: DisplayColumn, entry: FlatRow, checked: boolean): void {
  if (checked) {
    if (isSelected(entry.row)) return
    commitSelection([...selection.value, entry.row])
  } else {
    void col
    commitSelection(selection.value.filter((r) => !sameRow(r, entry.row)))
  }
}

/* ---------------- 行事件 / 当前行 ---------------- */

const currentRow = ref<BzTableRow | null>(null)

function onCellClick(entry: FlatRow, col: DisplayColumn, event: MouseEvent): void {
  emit('row-click', entry.row, col.view, event)
  if (props.highlightCurrentRow) {
    const old = currentRow.value
    if (old !== entry.row) {
      currentRow.value = entry.row
      emit('current-change', entry.row, old)
    }
  }
}

function isCurrent(entry: FlatRow): boolean {
  return currentRow.value !== null && sameRow(currentRow.value, entry.row)
}

/* ---------------- 尺寸 / 样式计算 ---------------- */

function normalizeSize(size: string | number | undefined): string | undefined {
  if (size === undefined) return undefined
  return typeof size === 'number' ? `${size}px` : size
}

const innerStyle = computed<Record<string, string | undefined>>(() => ({
  height: normalizeSize(props.height),
  maxHeight: normalizeSize(props.maxHeight),
}))

function numericWidth(col: DisplayColumn): number {
  const n = typeof col.width === 'number' ? col.width : Number(col.width)
  return Number.isFinite(n) && n > 0 ? n : 0
}

const fixedOffsets = computed(() => {
  const map = new Map<number, { left?: string, right?: string }>()
  let accLeft = 0
  for (const col of viewColumns.value) {
    if (col.fixed === 'left') {
      map.set(col.uid, { left: `${accLeft}px` })
      accLeft += numericWidth(col)
    }
  }
  let accRight = 0
  for (let i = viewColumns.value.length - 1; i >= 0; i--) {
    const col = viewColumns.value[i]
    if (col.fixed === 'right') {
      const entry = map.get(col.uid) ?? {}
      entry.right = `${accRight}px`
      map.set(col.uid, entry)
      accRight += numericWidth(col)
    }
  }
  return map
})

function fixedStyle(col: DisplayColumn): Record<string, string> {
  return fixedOffsets.value.get(col.uid) ?? {}
}

function colStyle(col: DisplayColumn): Record<string, string | undefined> {
  const fallback = col.type && !col.width ? { minWidth: '4em' } : {}
  return { width: normalizeSize(col.width), ...fallback, minWidth: normalizeSize(col.minWidth) }
}

function thStyle(col: DisplayColumn): Record<string, string | undefined> {
  return { textAlign: col.headerAlign ?? col.align ?? 'left', ...fixedStyle(col) }
}

function tdClass(col: DisplayColumn, entry: FlatRow): unknown[] {
  const classes: unknown[] = ['bz-table__cell']
  if (col.fixed === 'left') classes.push('bz-table__cell--fixed-left')
  if (col.fixed === 'right') classes.push('bz-table__cell--fixed-right')
  if (col.showOverflowTooltip) classes.push('bz-table__cell--ellipsis')
  if (col.className) classes.push(col.className)
  return classes
}

function tdStyle(col: DisplayColumn, entry: FlatRow): Record<string, string | undefined> {
  const style: Record<string, string | undefined> = {
    textAlign: col.align ?? (col.type ? 'center' : 'left'),
    ...fixedStyle(col),
  }
  if (treeEnabled.value && col.uid === treeIconColumnUid.value && entry.level > 0) {
    style.paddingLeft = `calc(var(--bz-comp-table-cell-padding-x) + ${entry.level}em)`
  }
  return style
}

function rowClass(entry: FlatRow): unknown[] {
  const classes: unknown[] = ['bz-table__row']
  if (props.highlightCurrentRow && isCurrent(entry)) classes.push('bz-table__row--current')
  if (typeof props.rowClassName === 'function') {
    const extra = props.rowClassName(entry.row, entry.index)
    if (extra) classes.push(extra)
  } else if (props.rowClassName) {
    classes.push(props.rowClassName)
  }
  return classes
}

const rootClass = computed(() => ({
  'bz-table--border': props.border,
  'bz-table--stripe': props.stripe,
  'bz-table--fixed-header': props.height !== undefined || props.maxHeight !== undefined,
}))

/* ---------------- 合计行 ---------------- */

const summaryCells = computed<string[]>(() => {
  const cols = viewColumns.value
  if (props.summaryMethod) {
    return props.summaryMethod({
      columns: cols.map((c) => c.view),
      rows: flatRows.value.map((e) => e.row),
    })
  }
  const sums = cols.map((col) => {
    if (!col.prop) return null
    const values = flatRows.value
      .map((e) => Number(resolveValue(e.row, col.prop)))
      .filter((n) => Number.isFinite(n))
    if (values.length === 0 || values.length !== flatRows.value.length) return null
    return values.reduce((acc, n) => acc + n, 0)
  })
  const labelIndex = sums.findIndex((s) => s === null)
  return cols.map((col, i) => {
    if (i === labelIndex) return '合计'
    const sum = sums[i]
    return sum === null ? '' : String(sum)
  })
})

/* ---------------- 插槽渲染 ---------------- */

function headerNodes(col: DisplayColumn): VNode[] | undefined {
  return col.record.slots.header?.({ column: col.view, $index: 0 })
}

function cellNodes(col: DisplayColumn, entry: FlatRow): VNode[] | undefined {
  return col.record.slots.default?.({ row: entry.row, column: col.view, $index: entry.index })
}

/* ---------------- 数据变化 / 生命周期 ---------------- */

watch(
  () => props.data,
  () => {
    if (reserveActive.value) return
    const alive = flatRows.value.map((e) => e.row)
    const next = selection.value.filter((r) => alive.some((row) => sameRow(r, row)))
    // 静默修剪（对齐 EP：数据源换页不额外抛 selection-change）
    selection.value = next
  },
)

onMounted(() => {
  reportBzDiagnostics({ host: rootRef.value })
})

defineExpose({
  clearSelection: () => commitSelection([]),
  toggleAllSelection: () => toggleAll(!allSelected.value),
})
</script>

<template>
  <div ref="rootRef" class="bz-table" :class="rootClass" v-bind="$attrs">
    <!-- 列注册容器：仅用于实例化 BzTableColumn，不产生可见 DOM -->
    <div class="bz-table__register" aria-hidden="true">
      <slot />
    </div>
    <div class="bz-table__inner" :style="innerStyle">
      <table class="bz-table__table" :aria-busy="loading ? 'true' : undefined">
        <colgroup>
          <col v-for="col in viewColumns" :key="`col-${col.uid}`" :style="colStyle(col)" />
        </colgroup>
        <thead>
          <tr>
            <th
              v-for="col in viewColumns"
              :key="`th-${col.uid}`"
              scope="col"
              class="bz-table__th"
              :class="[
                col.fixed === 'left' ? 'bz-table__cell--fixed-left' : '',
                col.fixed === 'right' ? 'bz-table__cell--fixed-right' : '',
                col.labelClassName,
              ]"
              :style="thStyle(col)"
              :aria-sort="ariaSort(col)"
            >
              <BzCheckbox
                v-if="col.type === 'selection'"
                :model-value="allSelected"
                :indeterminate="someSelected && !allSelected"
                :disabled="selectableFlatRows.length === 0"
                aria-label="全选"
                @update:model-value="toggleAll"
              />
              <button
                v-else-if="col.sortable"
                type="button"
                class="bz-table__sort-button"
                @click="cycleSort(col)"
              >
                <component :is="BzTableSlotNodes" v-if="col.record.slots.header" :nodes="headerNodes(col)" />
                <template v-else>{{ col.label }}</template>
                <span class="bz-table__sort-indicator" aria-hidden="true">
                  {{ sortState.prop === col.prop && sortState.order === 'ascending' ? '↑' : sortState.prop === col.prop && sortState.order === 'descending' ? '↓' : '↕' }}
                </span>
              </button>
              <component :is="BzTableSlotNodes" v-else-if="col.record.slots.header" :nodes="headerNodes(col)" />
              <template v-else>{{ col.label }}</template>
            </th>
          </tr>
        </thead>
        <tbody>
          <template v-for="entry in flatRows" :key="entry.key">
            <tr
              :class="rowClass(entry)"
              :data-row-key="entry.key"
              @dblclick="emit('row-dblclick', entry.row, null, $event)"
            >
              <td
                v-for="col in viewColumns"
                :key="`td-${col.uid}`"
                :class="tdClass(col, entry)"
                :style="tdStyle(col, entry)"
                :title="col.showOverflowTooltip ? cellText(col, entry.row, entry.index) : undefined"
                @click="onCellClick(entry, col, $event)"
              >
                <button
                  v-if="treeEnabled && col.uid === treeIconColumnUid && entry.hasChildren"
                  type="button"
                  class="bz-table__expand-button"
                  :aria-expanded="isExpanded(entry.key) ? 'true' : 'false'"
                  :aria-label="isExpanded(entry.key) ? '收起子行' : '展开子行'"
                  @click.stop="toggleTreeExpand(entry.key)"
                >
                  {{ isExpanded(entry.key) ? '▾' : '▸' }}
                </button>
                <BzCheckbox
                  v-if="col.type === 'selection'"
                  :model-value="isSelected(entry.row)"
                  :disabled="!rowSelectable(col, entry.row, entry.index)"
                  :aria-label="`选择行 ${entry.key}`"
                  @update:model-value="(checked: boolean) => toggleRow(col, entry, checked)"
                />
                <button
                  v-else-if="col.type === 'expand'"
                  type="button"
                  class="bz-table__expand-button"
                  :aria-expanded="expandedRowKeys.has(entry.key) ? 'true' : 'false'"
                  :aria-label="expandedRowKeys.has(entry.key) ? '收起详情' : '展开详情'"
                  @click.stop="toggleExpandRow(entry)"
                >
                  {{ expandedRowKeys.has(entry.key) ? '▾' : '▸' }}
                </button>
                <component
                  :is="BzTableSlotNodes"
                  v-else-if="col.record.slots.default"
                  :nodes="cellNodes(col, entry)"
                />
                <template v-else>{{ cellText(col, entry.row, entry.index) }}</template>
              </td>
            </tr>
            <tr
              v-if="expandColumn && expandedRowKeys.has(entry.key)"
              class="bz-table__expand-row"
            >
              <td class="bz-table__cell" :colspan="Math.max(1, viewColumns.length)">
                <component :is="BzTableSlotNodes" :nodes="expandNodes(entry)" />
              </td>
            </tr>
          </template>
          <tr v-if="flatRows.length === 0">
            <td class="bz-table__cell" :colspan="Math.max(1, viewColumns.length)">
              <div class="bz-table__empty">
                <slot name="empty">
                  <BzEmpty :title="emptyText" />
                </slot>
              </div>
            </td>
          </tr>
        </tbody>
        <tfoot v-if="showSummary && flatRows.length > 0">
          <tr>
            <td
              v-for="(cell, si) in summaryCells"
              :key="`sum-${si}`"
              class="bz-table__cell"
              :style="{ textAlign: viewColumns[si]?.align ?? 'left' }"
            >
              {{ cell }}
            </td>
          </tr>
        </tfoot>
      </table>
    </div>
    <div v-if="loading" class="bz-table__loading" role="status">
      <span class="bz-table__spinner" aria-hidden="true" />
      <span class="bz-table__loading-text">{{ loadingText }}</span>
    </div>
  </div>
</template>

<style scoped>
.bz-table {
  position: relative;
  width: 100%;
  font-family: var(--bz-font-family-sans);
  color: var(--bz-color-text-primary);
}

/* 列注册容器不可见、不参与布局（列组件本身零 DOM） */
.bz-table__register {
  display: none;
}

.bz-table__inner {
  width: 100%;
  overflow: auto;
  border: var(--bz-border-width) solid var(--bz-color-border-default);
  border-radius: var(--bz-radius-panel);
  background: var(--bz-color-surface-card);
}

.bz-table__table {
  width: 100%;
  border-collapse: separate;
  border-spacing: 0;
  font-size: var(--bz-comp-table-font-size);
}

.bz-table__th {
  height: var(--bz-comp-table-header-height);
  padding: 0 var(--bz-comp-table-cell-padding-x);
  border-bottom: var(--bz-border-width) solid var(--bz-color-border-default);
  background: var(--bz-color-surface-subtle);
  color: var(--bz-color-text-secondary);
  font-size: var(--bz-comp-table-header-font-size);
  font-weight: 600;
  text-align: left;
  white-space: nowrap;
}

/* sticky 表头：仅固定高度时启用；DOM 顺序不变，焦点顺序不受影响 */
.bz-table--fixed-header .bz-table__th {
  position: sticky;
  top: 0;
  z-index: 3;
}

.bz-table__sort-button {
  display: inline-flex;
  align-items: center;
  gap: var(--bz-space-inline-xs);
  padding: 0;
  border: 0;
  background: transparent;
  color: inherit;
  font: inherit;
  cursor: pointer;
}

.bz-table__sort-button:focus-visible {
  outline: var(--bz-focus-width) solid var(--bz-comp-focus-border-color);
  outline-offset: var(--bz-comp-focus-ring-offset);
}

.bz-table__sort-indicator {
  color: var(--bz-color-text-tertiary);
}

/* 行高三轴（表头高/行高/内距/字号）全部来自密度驱动组件令牌 */
.bz-table__row {
  height: var(--bz-comp-table-row-height);
}

.bz-table__row--current {
  background: var(--bz-color-action-soft);
}

.bz-table--stripe .bz-table__row:nth-child(even) {
  background: var(--bz-color-surface-subtle);
}

.bz-table__cell {
  padding: 0 var(--bz-comp-table-cell-padding-x);
  border-bottom: var(--bz-border-width) solid var(--bz-color-border-subtle);
  font-size: var(--bz-comp-table-font-size);
  line-height: var(--bz-line-height-tight);
  vertical-align: middle;
  text-align: left;
}

.bz-table__cell--ellipsis {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* 固定列：sticky + 脚本按数字列宽累计偏移（无数字宽时回落 0，见报告风险项） */
.bz-table__cell--fixed-left {
  position: sticky;
  left: 0;
  z-index: 2;
}

.bz-table__cell--fixed-right {
  position: sticky;
  right: 0;
  z-index: 2;
}

.bz-table__th.bz-table__cell--fixed-left,
.bz-table__th.bz-table__cell--fixed-right {
  z-index: 4;
}

.bz-table--border .bz-table__cell,
.bz-table--border .bz-table__th {
  border-right: var(--bz-border-width) solid var(--bz-color-border-subtle);
}

.bz-table__expand-button {
  padding: 0 var(--bz-space-inline-xs);
  border: 0;
  background: transparent;
  color: var(--bz-color-text-tertiary);
  font: inherit;
  cursor: pointer;
}

.bz-table__expand-button:focus-visible {
  outline: var(--bz-focus-width) solid var(--bz-comp-focus-border-color);
  outline-offset: var(--bz-comp-focus-ring-offset);
}

.bz-table__expand-row .bz-table__cell {
  background: var(--bz-color-surface-page);
}

.bz-table__empty {
  padding: var(--bz-space-stack-base) 0;
  color: var(--bz-color-text-tertiary);
  text-align: center;
}

.bz-table__loading {
  position: absolute;
  inset: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: var(--bz-space-inline-sm);
  background: var(--bz-color-overlay);
  color: var(--bz-color-text-inverse);
  z-index: 5;
}

.bz-table__spinner {
  width: 1.25em;
  height: 1.25em;
  border: 0.15em solid currentColor;
  border-top-color: transparent;
  border-radius: var(--bz-radius-pill);
  animation: bz-table-spin 0.8s linear infinite;
}

.bz-table__loading-text {
  font-size: var(--bz-comp-table-font-size);
}

@keyframes bz-table-spin {
  to {
    transform: rotate(360deg);
  }
}

@media (prefers-reduced-motion: reduce) {
  .bz-table__spinner {
    animation: none;
  }
}
</style>
