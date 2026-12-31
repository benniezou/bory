<script setup lang="ts" generic="T extends Record<string, unknown> = Record<string, unknown>">
import { computed, onMounted, ref, useAttrs } from 'vue'
import { reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import BzButton from '../../Bz/BzButton/BzButton.vue'
import BzCheckbox from '../../Bz/BzCheckbox/BzCheckbox.vue'
import BzEmpty from '../../Bz/BzEmpty/BzEmpty.vue'
import {
  formatErpCellText,
  formatErpMoney,
  formatErpNumber,
  formatErpDate,
  getErpRowKey,
  nextErpSort,
  resolveErpCellValue,
  resolveErpStatusCell,
  sortErpEntries,
} from './table.ts'
import type {
  ErpDataTableEmits,
  ErpDataTableProps,
  ErpTableColumn,
  ErpTableSort,
} from './ErpDataTable.types.ts'

defineOptions({ name: 'ErpDataTable', inheritAttrs: false })

const props = withDefaults(defineProps<ErpDataTableProps<T>>(), {
  rowKey: 'id',
  loading: false,
  error: null,
  selectable: false,
  selectedRowKeys: undefined,
  rowSelectable: undefined,
  defaultSort: undefined,
  emptyText: '暂无数据',
  errorText: '加载失败',
  retryText: '重试',
  loadingText: undefined,
  ariaLabel: undefined,
})

const emit = defineEmits<ErpDataTableEmits<T>>()
const attrs = useAttrs()
const rootRef = ref<HTMLElement | null>(null)
const internalSelectedKeys = ref<Array<string | number>>([])
const sortState = ref<ErpTableSort | null>(
  props.defaultSort ? { ...props.defaultSort } : null,
)

interface IndexedRow {
  row: T
  key: string | number
  sourceIndex: number
}

const baseRows = computed<IndexedRow[]>(() =>
  props.data.map((row, sourceIndex) => ({
    row,
    key: getErpRowKey(row, props.rowKey, sourceIndex),
    sourceIndex,
  })),
)

const sortedRows = computed<IndexedRow[]>(() => {
  const keyBySource = new Map<number, string | number>()
  for (const entry of baseRows.value) keyBySource.set(entry.sourceIndex, entry.key)
  return sortErpEntries(baseRows.value, props.columns, sortState.value).map((entry) => ({
    row: entry.row,
    key: keyBySource.get(entry.sourceIndex) ?? entry.sourceIndex,
    sourceIndex: entry.sourceIndex,
  }))
})

const effectiveSelectedKeys = computed<Array<string | number>>(
  () => props.selectedRowKeys ?? internalSelectedKeys.value,
)
const selectedKeySet = computed(() => new Set(effectiveSelectedKeys.value))
const selectableRows = computed<IndexedRow[]>(() => {
  if (!props.selectable) return []
  return baseRows.value.filter((entry) =>
    props.rowSelectable ? props.rowSelectable(entry.row) : true,
  )
})
const allSelected = computed(() => {
  const rows = selectableRows.value
  return rows.length > 0 && rows.every((entry) => selectedKeySet.value.has(entry.key))
})
const someSelected = computed(() =>
  selectableRows.value.some((entry) => selectedKeySet.value.has(entry.key)),
)
const hasError = computed(
  () => props.error !== null && props.error !== undefined && props.error !== '',
)
const loadingLabel = computed(() => props.loadingText ?? '加载中…')
const colSpan = computed(() => Math.max(1, props.columns.length + (props.selectable ? 1 : 0)))

function columnStyle(column: ErpTableColumn<T>): Record<string, string | undefined> {
  return {
    width: normalizeSize(column.width),
    minWidth: normalizeSize(column.minWidth),
    textAlign: resolveAlign(column),
  }
}

function normalizeSize(size: number | string | undefined): string | undefined {
  if (size === undefined) return undefined
  return typeof size === 'number' ? `${size}px` : size
}

function resolveAlign(column: ErpTableColumn<T>): 'left' | 'center' | 'right' {
  if (column.align) return column.align
  if (column.type === 'number' || column.type === 'money') return 'right'
  if (column.type === 'status' || column.type === 'date' || column.type === 'index') {
    return 'center'
  }
  return 'left'
}

function sortAria(column: ErpTableColumn<T>): 'ascending' | 'descending' | 'none' | undefined {
  if (!column.sortable) return undefined
  if (sortState.value?.key !== column.key) return 'none'
  if (sortState.value.order === 'asc') return 'ascending'
  if (sortState.value.order === 'desc') return 'descending'
  return 'none'
}

function sortIndicator(column: ErpTableColumn<T>): string {
  if (sortState.value?.key !== column.key) return '↕'
  if (sortState.value.order === 'asc') return '↑'
  if (sortState.value.order === 'desc') return '↓'
  return '↕'
}

function toggleSort(column: ErpTableColumn<T>): void {
  if (!column.sortable) return
  const next = nextErpSort(sortState.value, column.key)
  sortState.value = next
  emit('sort-change', { ...next })
}

function cellText(row: T, column: ErpTableColumn<T>, rowIndex: number): string {
  const value = resolveErpCellValue(row, column)
  return formatErpCellText(value, column, row, rowIndex)
}

function statusOf(row: T, column: ErpTableColumn<T>) {
  return resolveErpStatusCell(resolveErpCellValue(row, column), column.statusMap)
}

function codeAria(row: T, column: ErpTableColumn<T>, rowIndex: number): string {
  const text = cellText(row, column, rowIndex)
  return text === '—' ? '编码为空' : `编码：${text}`
}

function isRowSelectable(row: T): boolean {
  return props.rowSelectable ? props.rowSelectable(row) : true
}

function isRowSelected(key: string | number): boolean {
  return selectedKeySet.value.has(key)
}

function commitSelection(nextKeys: Array<string | number>): void {
  const next = [...nextKeys]
  if (props.selectedRowKeys === undefined) {
    internalSelectedKeys.value = next
  }
  const selected = new Set(next)
  const rows = props.data.filter((row, index) =>
    selected.has(getErpRowKey(row, props.rowKey, index)),
  )
  emit('update:selectedRowKeys', next)
  emit('selection-change', next, rows)
}

function toggleAll(checked: boolean): void {
  if (props.loading) return
  const rows = selectableRows.value
  if (rows.length === 0) return
  const current = effectiveSelectedKeys.value
  if (checked) {
    const currentSet = new Set(current)
    const missing = rows.map((entry) => entry.key).filter((key) => !currentSet.has(key))
    commitSelection([...current, ...missing])
  } else {
    const rowKeys = new Set(rows.map((entry) => entry.key))
    commitSelection(current.filter((key) => !rowKeys.has(key)))
  }
}

function toggleRow(key: string | number, checked: boolean): void {
  if (props.loading) return
  const current = effectiveSelectedKeys.value
  const already = current.includes(key)
  if (already === checked) return
  if (checked) {
    commitSelection([...current, key])
  } else {
    commitSelection(current.filter((item) => item !== key))
  }
}

function handleRowClick(row: T, index: number): void {
  emit('row-click', row, index)
}

onMounted(() => {
  reportBzDiagnostics({ host: rootRef.value })
})
</script>

<template>
  <div ref="rootRef" class="bz-erp-data-table" v-bind="attrs">
    <div v-if="loading" class="bz-erp-data-table__loading" role="status">
      {{ loadingLabel }}
    </div>
    <div class="bz-erp-data-table__scroll">
      <table
        class="bz-erp-data-table__table"
        :aria-label="ariaLabel"
        :aria-busy="loading ? 'true' : undefined"
      >
        <colgroup v-if="selectable || columns.length > 0">
          <col v-if="selectable" class="bz-erp-data-table__select-col" />
          <col
            v-for="column in columns"
            :key="`col-${column.key}`"
            :style="columnStyle(column)"
          />
        </colgroup>
        <thead>
          <tr>
            <th v-if="selectable" scope="col" class="bz-erp-data-table__select-cell">
              <BzCheckbox
                :model-value="allSelected"
                :indeterminate="someSelected && !allSelected"
                :disabled="selectableRows.length === 0 || loading"
                aria-label="全选"
                @update:model-value="toggleAll"
              />
            </th>
            <th
              v-for="column in columns"
              :key="column.key"
              scope="col"
              class="bz-erp-data-table__th"
              :aria-sort="sortAria(column)"
              :style="columnStyle(column)"
            >
              <button
                v-if="column.sortable"
                type="button"
                class="bz-erp-data-table__sort"
                @click="toggleSort(column)"
              >
                <slot :name="`header-${column.key}`" :column="column">
                  {{ column.title }}
                </slot>
                <span class="bz-erp-data-table__sort-indicator" aria-hidden="true">
                  {{ sortIndicator(column) }}
                </span>
              </button>
              <slot v-else :name="`header-${column.key}`" :column="column">
                {{ column.title }}
              </slot>
            </th>
          </tr>
        </thead>
        <tbody>
          <tr v-if="hasError && !loading" class="bz-erp-data-table__state-row">
            <td :colspan="colSpan">
              <slot name="error" :error="error">
                <div class="bz-erp-data-table__error" role="alert">
                  <span class="bz-erp-data-table__error-text">{{ error || errorText }}</span>
                  <!-- 局部密度作用域（D14）：只覆盖重试区控件，不落到表格/行/单元格/分页/筛选。
                       容器 display:contents 参与继承但不生成盒子，保证与包 span 前逐像素一致。 -->
                  <span class="bz-erp-data-table__retry" data-bz-density="compact">
                    <BzButton variant="secondary" @click="emit('retry')">
                      {{ retryText }}
                    </BzButton>
                  </span>
                </div>
              </slot>
            </td>
          </tr>
          <tr v-else-if="loading && sortedRows.length === 0" class="bz-erp-data-table__state-row">
            <td :colspan="colSpan">
              <div class="bz-erp-data-table__state-text" role="status">
                {{ loadingLabel }}
              </div>
            </td>
          </tr>
          <tr v-else-if="sortedRows.length === 0" class="bz-erp-data-table__state-row">
            <td :colspan="colSpan">
              <!--
                R-ah-3：默认空状态统一为 BzEmpty（原来是一行纯文字，与现网 300 个文件带图 el-empty 不一致）。
                边界：只替换**默认值**，业务显式提供的 #empty 插槽照旧优先；不传 imageSize，
                让插图边长走 BzEmpty 冻结契约定下的密度派生（compact 60 / standard 72 / comfortable 80）。
                emptyText 映射到 title 而非 description：旧实现里 emptyText 是唯一主文案，
                接到 description 位会与 BzEmpty 的默认标题叠成「暂无数据 / 暂无库存数据」两行（实测已复现）。
              -->
              <slot name="empty" :columns="columns">
                <BzEmpty :title="emptyText" />
              </slot>
            </td>
          </tr>
          <template v-else>
            <tr
              v-for="(entry, rowIndex) in sortedRows"
              :key="String(entry.key)"
              class="bz-erp-data-table__row"
              :class="{ 'bz-erp-data-table__row--selected': selectable && isRowSelected(entry.key) }"
              :aria-selected="selectable ? (isRowSelected(entry.key) ? 'true' : 'false') : undefined"
              @click="handleRowClick(entry.row, rowIndex)"
            >
              <td v-if="selectable" class="bz-erp-data-table__select-cell" @click.stop>
                <BzCheckbox
                  :model-value="isRowSelected(entry.key)"
                  :disabled="!isRowSelectable(entry.row) || loading"
                  :aria-label="`选择行 ${entry.key}`"
                  @update:model-value="(checked) => toggleRow(entry.key, checked)"
                />
              </td>
              <td
                v-for="column in columns"
                :key="column.key"
                class="bz-erp-data-table__cell"
                :style="columnStyle(column)"
              >
                <slot
                  :name="`cell-${column.key}`"
                  :row="entry.row"
                  :value="resolveErpCellValue(entry.row, column)"
                  :index="rowIndex"
                  :column="column"
                >
                  <span
                    v-if="column.type === 'status' && !column.formatter"
                    class="bz-erp-data-table__status"
                    :class="`bz-erp-data-table__status--${statusOf(entry.row, column).tone}`"
                  >
                    <span
                      v-if="statusOf(entry.row, column).icon"
                      class="bz-erp-data-table__status-icon"
                      aria-hidden="true"
                    >{{ statusOf(entry.row, column).icon }}</span>
                    <span v-else class="bz-erp-data-table__status-dot" aria-hidden="true" />
                    <span>{{ statusOf(entry.row, column).label }}</span>
                  </span>
                  <code
                    v-else-if="column.type === 'code' && !column.formatter"
                    class="bz-erp-data-table__code"
                    :aria-label="codeAria(entry.row, column, rowIndex)"
                  >{{ cellText(entry.row, column, rowIndex) }}</code>
                  <span
                    v-else
                    :class="{
                      'bz-erp-data-table__number':
                        column.type === 'number' || column.type === 'money',
                    }"
                  >{{ cellText(entry.row, column, rowIndex) }}</span>
                </slot>
              </td>
            </tr>
          </template>
        </tbody>
      </table>
    </div>
  </div>
</template>

<style scoped>
.bz-erp-data-table {
  display: flex;
  flex-direction: column;
  gap: var(--bz-space-stack-sm);
  width: 100%;
  font-family: var(--bz-font-family-sans);
  color: var(--bz-color-text-primary);
}

.bz-erp-data-table__loading {
  font-size: var(--bz-font-size-sm);
  line-height: var(--bz-line-height-tight);
  color: var(--bz-color-text-secondary);
}

.bz-erp-data-table__scroll {
  width: 100%;
  overflow-x: auto;
  border: var(--bz-border-width) solid var(--bz-color-border-default);
  border-radius: var(--bz-radius-panel);
  background: var(--bz-color-surface-card);
}

.bz-erp-data-table__table {
  width: 100%;
  border-collapse: collapse;
  table-layout: auto;
  font-size: var(--bz-comp-table-font-size);
}

.bz-erp-data-table__select-col {
  width: var(--bz-comp-table-row-height);
}

.bz-erp-data-table__th {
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

.bz-erp-data-table__sort {
  display: inline-flex;
  align-items: center;
  gap: var(--bz-space-inline-xs);
  width: 100%;
  padding: 0;
  border: 0;
  background: transparent;
  color: inherit;
  font: inherit;
  text-align: inherit;
  cursor: pointer;
}

.bz-erp-data-table__sort:focus-visible {
  outline: var(--bz-focus-width) solid var(--bz-comp-focus-border-color);
  outline-offset: var(--bz-comp-focus-ring-offset);
}

.bz-erp-data-table__sort-indicator {
  color: var(--bz-color-text-tertiary);
}

.bz-erp-data-table__row {
  height: var(--bz-comp-table-row-height);
  border-bottom: var(--bz-border-width) solid var(--bz-color-border-subtle);
}

.bz-erp-data-table__row:last-child {
  border-bottom: 0;
}

.bz-erp-data-table__row--selected {
  background: var(--bz-color-action-soft);
}

.bz-erp-data-table__select-cell {
  width: var(--bz-comp-table-row-height);
  padding: 0 var(--bz-comp-table-cell-padding-x);
  text-align: center;
}

.bz-erp-data-table__cell {
  padding: 0 var(--bz-comp-table-cell-padding-x);
  font-size: var(--bz-comp-table-font-size);
  line-height: var(--bz-line-height-tight);
  vertical-align: middle;
}

.bz-erp-data-table__number {
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}

.bz-erp-data-table__code {
  padding: var(--bz-space-inline-xs) var(--bz-space-inline-sm);
  border-radius: var(--bz-radius-control);
  background: var(--bz-color-surface-subtle);
  font-family: var(--bz-font-family-mono);
  font-size: var(--bz-font-size-xs);
  white-space: nowrap;
}

.bz-erp-data-table__status {
  display: inline-flex;
  align-items: center;
  gap: var(--bz-comp-status-gap);
  max-width: 100%;
  padding: var(--bz-space-inline-xs) var(--bz-comp-status-padding-x);
  border: var(--bz-border-width) solid var(--bz-color-tone-mute-border);
  border-radius: var(--bz-radius-chip);
  background: var(--bz-color-tone-mute-bg);
  color: var(--bz-color-text-primary);
  font-size: var(--bz-font-size-xs);
  line-height: var(--bz-line-height-tight);
  white-space: nowrap;
}

.bz-erp-data-table__status--info {
  border-color: var(--bz-color-tone-info-border);
  background: var(--bz-color-tone-info-bg);
}

.bz-erp-data-table__status--success {
  border-color: var(--bz-color-tone-ok-border);
  background: var(--bz-color-tone-ok-bg);
}

.bz-erp-data-table__status--warning {
  border-color: var(--bz-color-tone-warn-border);
  background: var(--bz-color-tone-warn-bg);
}

.bz-erp-data-table__status--danger {
  border-color: var(--bz-color-tone-bad-border);
  background: var(--bz-color-tone-bad-bg);
}

.bz-erp-data-table__status-dot {
  flex: 0 0 auto;
  width: var(--bz-space-inline-xs);
  height: var(--bz-space-inline-xs);
  border-radius: var(--bz-radius-pill);
  background: var(--bz-color-text-tertiary);
}

.bz-erp-data-table__status--info .bz-erp-data-table__status-dot {
  background: var(--bz-color-status-info);
}

.bz-erp-data-table__status--success .bz-erp-data-table__status-dot {
  background: var(--bz-color-status-success);
}

.bz-erp-data-table__status--warning .bz-erp-data-table__status-dot {
  background: var(--bz-color-status-warning);
}

.bz-erp-data-table__status--danger .bz-erp-data-table__status-dot {
  background: var(--bz-color-status-danger);
}

.bz-erp-data-table__status-icon {
  flex: 0 0 auto;
}

.bz-erp-data-table__state-row {
  height: var(--bz-comp-table-row-height);
}

.bz-erp-data-table__state-text {
  padding: var(--bz-space-stack-base) 0;
  color: var(--bz-color-text-tertiary);
  font-size: var(--bz-comp-table-font-size);
  text-align: center;
}

.bz-erp-data-table__error {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: var(--bz-space-inline-sm);
  padding: var(--bz-space-stack-base) 0;
}

.bz-erp-data-table__error-text {
  color: var(--bz-color-status-danger);
  font-size: var(--bz-comp-table-font-size);
}

/* 密度作用域容器：不生成盒子（不改变布局），仅承载局部密度属性供后代继承 */
.bz-erp-data-table__retry {
  display: contents;
}
</style>
