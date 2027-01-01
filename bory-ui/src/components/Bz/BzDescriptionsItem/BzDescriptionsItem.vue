<script setup lang="ts">
/**
 * BzDescriptionsItem · 描述项（对标 EP el-descriptions-item，主仓实测 4796 处）
 * ---------------------------------------------------------------------------
 * 用法口径（普查证据）：只用到 label（4790）与 span（519），其余 EP 入参实测 0 使用。
 *
 * 渲染分工：
 *  · 容器 border=true 时**本件不渲染**——跨列与断行要整行协同，单元格由父件产出真 th/td；
 *  · 非 border 时本件自渲染 `div > dt + dd`（HTML 允许 div 包裹 dt/dd），
 *    横向排布交给容器的 CSS Grid，本件只声明自己占几列（grid-column: span n）；
 *  · 脱离容器单独使用时降级为「横向单条」，仍保证 dt/dd 语义与空值占位。
 *
 * 尺寸：字号/行高/内距全部走 --bz-comp-descriptions-*（三档密度派生），无 size prop。
 */
import { computed, useAttrs, useSlots } from 'vue'
import {
  BZ_DESCRIPTIONS_EMPTY_ALT_TEXT,
  BZ_DESCRIPTIONS_EMPTY_TEXT,
  clampBzDescriptionsSpan,
  isBzDescriptionsContentEmpty,
  useBzDescriptionsContext,
} from '../_internal/descriptionsContext.ts'
import type { BzDescriptionsItemProps } from './BzDescriptionsItem.types.ts'

defineOptions({ name: 'BzDescriptionsItem', inheritAttrs: false })

const props = withDefaults(defineProps<BzDescriptionsItemProps>(), {
  label: '',
  span: 1,
  align: undefined,
  emptyText: undefined,
})

const attrs = useAttrs()
const slots = useSlots()
const context = useBzDescriptionsContext()

/** 容器为边框模式时单元格归父件，本件不再产出第二个值节点 */
const selfRendered = computed(() => !context?.border.value)

const columnValue = computed(() => context?.column.value ?? 3)
const spanValue = computed(() => clampBzDescriptionsSpan(props.span, columnValue.value))
const vertical = computed(() => context?.direction.value === 'vertical')
const labelWidth = computed(() => context?.labelWidth.value)
const labelAlign = computed(() => context?.labelAlign.value)
const emptyTextValue = computed(() => props.emptyText ?? context?.emptyText.value ?? BZ_DESCRIPTIONS_EMPTY_TEXT)

const hasLabel = computed(() => Boolean(slots.label) || props.label.trim() !== '')
const isEmpty = computed(() => isBzDescriptionsContentEmpty(slots.default?.() ?? []))
const showPlaceholder = computed(() => isEmpty.value && emptyTextValue.value !== '')

const rootClass = computed(() => ({ 'bz-descriptions-item--vertical': vertical.value }))
/** span=1 是默认列宽，不写内联样式，避免给 DOM 增加噪声 */
const rootStyle = computed(() => (spanValue.value > 1 ? { gridColumn: `span ${spanValue.value}` } : undefined))
const labelStyle = computed(() => {
  const style: Record<string, string> = {}
  if (labelWidth.value) style.width = labelWidth.value
  if (labelAlign.value) style.textAlign = labelAlign.value
  return Object.keys(style).length ? style : undefined
})
const contentStyle = computed(() => (props.align ? { textAlign: props.align } : undefined))
</script>

<template>
  <div v-if="selfRendered" class="bz-descriptions-item" :class="rootClass" :style="rootStyle" v-bind="attrs">
    <dt v-if="hasLabel" class="bz-descriptions-item__label" :style="labelStyle">
      <slot name="label">{{ label }}</slot>
    </dt>
    <dd class="bz-descriptions-item__content" :style="contentStyle">
      <slot v-if="!isEmpty" />
      <template v-else-if="showPlaceholder">
        <span class="bz-descriptions-item__empty" aria-hidden="true">{{ emptyTextValue }}</span>
        <span class="bz-descriptions-item__empty-alt">{{ BZ_DESCRIPTIONS_EMPTY_ALT_TEXT }}</span>
      </template>
    </dd>
  </div>
</template>

<style scoped>
.bz-descriptions-item {
  display: flex;
  flex-direction: row;
  align-items: baseline;
  gap: var(--bz-comp-descriptions-gap);
  min-width: 0;
  color: var(--bz-color-text-primary);
  font-size: var(--bz-comp-descriptions-font-size);
  line-height: var(--bz-comp-descriptions-line-height);
}

/* 上下结构：表头在上、值在下，此时不再需要行内间距 */
.bz-descriptions-item--vertical {
  flex-direction: column;
  align-items: stretch;
  gap: var(--bz-comp-descriptions-cell-padding-y);
}

.bz-descriptions-item__label {
  flex: 0 0 auto;
  color: var(--bz-color-text-secondary);
  font-size: var(--bz-comp-descriptions-label-font-size);
  font-weight: 500;
  overflow-wrap: anywhere;
}

.bz-descriptions-item__content {
  /* 浏览器对 dd 自带 margin，网格/弹性布局下会造成偏移，这里归零由 gap 负责间距 */
  flex: 1 1 auto;
  min-width: 0;
  margin: 0;
  padding-block: var(--bz-comp-descriptions-cell-padding-y);
  color: var(--bz-color-text-primary);
  font-variant-numeric: tabular-nums;
  overflow-wrap: anywhere;
}

.bz-descriptions-item__empty {
  color: var(--bz-comp-descriptions-empty-color);
}

.bz-descriptions-item__empty-alt {
  position: absolute;
  width: var(--bz-comp-descriptions-sr-size);
  height: var(--bz-comp-descriptions-sr-size);
  margin: calc(var(--bz-comp-descriptions-sr-size) * -1);
  overflow: hidden;
  clip-path: inset(50%);
  white-space: nowrap;
}
</style>
