<script setup lang="ts">
/**
 * BzDescriptions · 描述列表容器（对标 EP el-descriptions，主仓实测 405 处）
 * ---------------------------------------------------------------------------
 * 两种渲染模式（互斥）：
 *  · border：本件产出真 `<table>`，表头用 th + scope（横向 row / 纵向 col），跨列用 colspan。
 *    选择真表格而非 div 网格的理由：详情表本质是「表头 → 值」的二维关系，
 *    屏幕阅读器需要靠 scope / colspan 才能把值念回它属于哪个表头。
 *  · 非 border：容器只给出 CSS Grid（grid-template-columns 由 column 计算），
 *    dt/dd 由子项自己渲染，避免为了排布把子项实例毁掉。
 *
 * 密度：字号、行高、单元格内距、格间距全部来自 --bz-comp-descriptions-*（三档派生），
 * 本件不声明 data-bz-density，也不接受 size prop。
 *
 * 无障碍：挂载时在就近密度作用域上报诊断（BZ-R02，绝不静默塌陷）；标题接成表格的
 * aria-labelledby，读屏进入区域即可知道「这是什么的详情」。
 */
import { computed, defineComponent, Fragment, h, onMounted, ref, useAttrs, useSlots, type PropType, type VNode } from 'vue'
import { reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import { nextBzId } from '../_internal/id.ts'
import {
  BZ_DESCRIPTIONS_EMPTY_ALT_TEXT,
  BZ_DESCRIPTIONS_EMPTY_TEXT,
  buildBzDescriptionsRows,
  collectBzDescriptionsItems,
  normalizeBzDescriptionsColumn,
  provideBzDescriptionsContext,
  type BzDescriptionsCellModel,
} from '../_internal/descriptionsContext.ts'
import type { BzDescriptionsProps } from './BzDescriptions.types.ts'

defineOptions({ name: 'BzDescriptions', inheritAttrs: false })

const props = withDefaults(defineProps<BzDescriptionsProps>(), {
  column: 3,
  direction: 'horizontal',
  border: false,
  title: '',
  labelWidth: undefined,
  labelAlign: undefined,
  emptyText: BZ_DESCRIPTIONS_EMPTY_TEXT,
})

const attrs = useAttrs()
const slots = useSlots()
const rootRef = ref<HTMLElement | null>(null)

const columnValue = computed(() => normalizeBzDescriptionsColumn(props.column))
const vertical = computed(() => props.direction === 'vertical')
const hasTitle = computed(() => Boolean(slots.title) || props.title.trim() !== '')
const titleId = nextBzId('bz-descriptions-title')
const labelledBy = computed(() => (hasTitle.value ? titleId : undefined))

// 边框模式：单元格归本件产出，因此要先读出子项声明的 label / span / 内容。
// 非边框模式不读 slot（渲染交给子件），避免把页面的插槽函数调用两次。
const items = computed(() =>
  collectBzDescriptionsItems(slots.default?.() ?? [], {
    column: columnValue.value,
    emptyText: props.emptyText,
  }),
)
const borderRows = computed<BzDescriptionsCellModel[][]>(() =>
  props.border ? buildBzDescriptionsRows(items.value, columnValue.value, props.direction) : [],
)
const hasItems = computed(() => (props.border ? items.value.length > 0 : true))

/** 子项插槽产物在此展开为单元格内容（模板无法直接铺一个 VNode 数组） */
const CellNodes = defineComponent({
  name: 'BzDescriptionsCellNodes',
  props: { nodes: { type: Array as PropType<unknown[]>, default: () => [] } },
  setup: (cellProps) => () => h(Fragment, cellProps.nodes as VNode[]),
})

provideBzDescriptionsContext({
  column: columnValue,
  direction: computed(() => props.direction),
  border: computed(() => props.border),
  labelWidth: computed(() => props.labelWidth || undefined),
  labelAlign: computed(() => props.labelAlign),
  emptyText: computed(() => props.emptyText),
})

function labelScope(cell: BzDescriptionsCellModel): 'row' | 'col' | undefined {
  if (cell.kind !== 'label') return undefined
  return vertical.value ? 'col' : 'row'
}

function labelStyle(cell: BzDescriptionsCellModel): Record<string, string> | undefined {
  if (cell.kind !== 'label') return undefined
  const style: Record<string, string> = {}
  if (props.labelWidth) style.width = props.labelWidth
  if (props.labelAlign) style.textAlign = props.labelAlign
  return Object.keys(style).length ? style : undefined
}

function contentStyle(cell: BzDescriptionsCellModel): Record<string, string> | undefined {
  if (!cell.item.align) return undefined
  return { textAlign: cell.item.align }
}

const listStyle = computed(() => ({ gridTemplateColumns: `repeat(${columnValue.value}, minmax(0, 1fr))` }))

// BZ-R02：只有容器上报，一张 20 项的详情表最多产生一条「密度未初始化」日志
onMounted(() => {
  reportBzDiagnostics({ host: rootRef.value })
})
</script>

<template>
  <div ref="rootRef" class="bz-descriptions" :class="{ 'bz-descriptions--border': border }" v-bind="attrs">
    <div v-if="hasTitle" class="bz-descriptions__header">
      <div :id="titleId" class="bz-descriptions__title">
        <slot name="title">{{ title }}</slot>
      </div>
    </div>

    <table v-if="border && hasItems" class="bz-descriptions__table" :aria-labelledby="labelledBy">
      <tbody>
        <tr v-for="(row, rowIndex) in borderRows" :key="`row-${rowIndex}`">
          <template v-for="cell in row" :key="cell.item.key">
            <th
              v-if="cell.kind === 'label'"
              class="bz-descriptions__label"
              :class="{ 'bz-descriptions__label--blank': cell.blank }"
              :scope="labelScope(cell)"
              :colspan="cell.colspan > 1 ? cell.colspan : undefined"
              :aria-hidden="cell.blank ? 'true' : undefined"
              :style="labelStyle(cell)"
            >
              <CellNodes v-if="cell.item.labelNodes" :nodes="cell.item.labelNodes" />
              <template v-else>{{ cell.item.label }}</template>
            </th>
            <td
              v-else
              class="bz-descriptions__content"
              :colspan="cell.colspan > 1 ? cell.colspan : undefined"
              :style="contentStyle(cell)"
            >
              <template v-if="cell.item.empty && cell.item.emptyText">
                <span class="bz-descriptions__empty" aria-hidden="true">{{ cell.item.emptyText }}</span>
                <span class="bz-descriptions__empty-alt">{{ BZ_DESCRIPTIONS_EMPTY_ALT_TEXT }}</span>
              </template>
              <CellNodes v-else-if="!cell.item.empty" :nodes="cell.item.contentNodes" />
            </td>
          </template>
        </tr>
      </tbody>
    </table>

    <dl v-else-if="hasItems" class="bz-descriptions__list" :style="listStyle" :aria-labelledby="labelledBy">
      <slot />
    </dl>
  </div>
</template>

<style scoped>
.bz-descriptions {
  display: block;
  color: var(--bz-color-text-primary);
  font-size: var(--bz-comp-descriptions-font-size);
  line-height: var(--bz-comp-descriptions-line-height);
}

/* 边框模式的圆角靠容器裁切，表格自身的边框才不会顶出方角 */
.bz-descriptions--border {
  border-radius: var(--bz-radius-control);
  overflow: hidden;
}

.bz-descriptions__header {
  display: flex;
  align-items: baseline;
  gap: var(--bz-comp-descriptions-gap);
  margin-block-end: var(--bz-space-stack-sm);
}

.bz-descriptions__title {
  color: var(--bz-color-text-primary);
  font-size: var(--bz-font-size-base);
  font-weight: 600;
  line-height: var(--bz-line-height-base);
}

.bz-descriptions__list {
  display: grid;
  gap: var(--bz-comp-descriptions-gap);
  margin: 0;
}

.bz-descriptions__table {
  width: 100%;
  border-collapse: collapse;
  table-layout: auto;
}

/* 边框由单元格画（border-collapse 下比画在 tr 上更稳定，跨列格也不会漏边） */
.bz-descriptions__table th,
.bz-descriptions__table td {
  border: var(--bz-border-width) solid var(--bz-color-border-default);
  padding: var(--bz-comp-descriptions-cell-padding-y) var(--bz-comp-descriptions-cell-padding-x);
  text-align: start;
  vertical-align: middle;
  overflow-wrap: anywhere;
}

.bz-descriptions__label {
  color: var(--bz-color-text-secondary);
  font-size: var(--bz-comp-descriptions-label-font-size);
  font-weight: 500;
}

/* 边框模式的表头列出浅底：业务里 98.5% 的详情表用 border，浅底是它们的既有视觉（EP 同款） */
.bz-descriptions__table .bz-descriptions__label {
  background: var(--bz-color-surface-subtle);
}

/* 没有表头的项仍占一格，但视觉退让成值区，避免出现一块无名的表头底色 */
.bz-descriptions__table .bz-descriptions__label--blank {
  background: var(--bz-color-surface-card);
  font-weight: 400;
}

.bz-descriptions__content {
  color: var(--bz-color-text-primary);
  font-variant-numeric: tabular-nums;
}

.bz-descriptions__empty {
  color: var(--bz-comp-descriptions-empty-color);
}

/* 占位符只服务视觉；屏幕阅读器需要一句真实文本，否则整格被念成空白 */
.bz-descriptions__empty-alt {
  position: absolute;
  width: var(--bz-comp-descriptions-sr-size);
  height: var(--bz-comp-descriptions-sr-size);
  margin: calc(var(--bz-comp-descriptions-sr-size) * -1);
  overflow: hidden;
  clip-path: inset(50%);
  white-space: nowrap;
}
</style>
