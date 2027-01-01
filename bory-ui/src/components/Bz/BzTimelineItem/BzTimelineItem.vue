<!--
  BzTimelineItem · 时间轴条目（对照 EP el-timeline-item）
  无障碍：rail（轴线+节点）纯装饰，aria-hidden；时间戳与内容的 DOM 顺序即视觉顺序
  （placement 通过条件渲染实现，不用 order/flex 反转，读屏序不受影响）。
  tone 只落修饰类、颜色由状态令牌经 currentColor 驱动，零内联字面色。
-->
<script setup lang="ts">
import { computed, onMounted, ref, useAttrs, watch } from 'vue'
import {
  reportBzDiagnosticOnce,
  reportBzDiagnostics,
} from '../../../design-system/runtime/diagnostics.ts'
import type {
  BzTimelineItemProps,
  BzTimelineTone,
} from './BzTimelineItem.types.ts'

defineOptions({ name: 'BzTimelineItem', inheritAttrs: false })

const props = withDefaults(defineProps<BzTimelineItemProps>(), {
  timestamp: undefined,
  placement: 'bottom',
  tone: undefined,
  hollow: false,
  size: 'normal',
})

const attrs = useAttrs()
const rootRef = ref<HTMLElement | null>(null)

const TONES: readonly string[] = ['primary', 'success', 'warning', 'danger', 'info']
const PLACEMENTS: readonly string[] = ['top', 'bottom']
const SIZES: readonly string[] = ['normal', 'large']
/** EP 缺省（不传 type）为灰色节点，对应 info 档 */
const DEFAULT_TONE: BzTimelineTone = 'info'

const placementValid = computed(() => PLACEMENTS.includes(props.placement))
const toneValid = computed(() => props.tone === undefined || TONES.includes(props.tone))
const sizeValid = computed(() => SIZES.includes(props.size))

const resolvedTone = computed<BzTimelineTone>(
  () => (toneValid.value ? props.tone ?? DEFAULT_TONE : DEFAULT_TONE),
)
const isTop = computed(() => placementValid.value && props.placement === 'top')
const isLarge = computed(() => sizeValid.value && props.size === 'large')
const hasTimestamp = computed(() => Boolean(props.timestamp))

const classes = computed(() => [
  'bz-timeline-item',
  `bz-timeline-item--${resolvedTone.value}`,
  {
    'bz-timeline-item--hollow': props.hollow,
    'bz-timeline-item--large': isLarge.value,
  },
])

function reportInvalidAttrs(): void {
  if (!import.meta.env.DEV) return
  const bad: string[] = []
  if (!placementValid.value) bad.push(`placement="${props.placement}"`)
  if (!toneValid.value) bad.push(`tone="${props.tone}"`)
  if (!sizeValid.value) bad.push(`size="${props.size}"`)
  if (bad.length === 0) return
  reportBzDiagnosticOnce(
    'timeline-item-attr-unknown',
    `[BZ] BzTimelineItem 收到未知枚举值 ${bad.join('、')}，已按默认值渲染。` +
      '合法值：placement top|bottom；tone primary|success|warning|danger|info；size normal|large。',
  )
}

onMounted(() => {
  reportInvalidAttrs()
  reportBzDiagnostics({ host: rootRef.value })
})

watch(() => [props.placement, props.tone, props.size], reportInvalidAttrs)
</script>

<template>
  <li ref="rootRef" :class="classes" v-bind="attrs">
    <span class="bz-timeline-item__rail" aria-hidden="true">
      <span class="bz-timeline-item__tail" />
      <span class="bz-timeline-item__node" />
    </span>
    <div class="bz-timeline-item__main">
      <span v-if="hasTimestamp && isTop" class="bz-timeline-item__timestamp">{{ timestamp }}</span>
      <div class="bz-timeline-item__content"><slot /></div>
      <span v-if="hasTimestamp && !isTop" class="bz-timeline-item__timestamp">{{ timestamp }}</span>
    </div>
  </li>
</template>

<style scoped>
.bz-timeline-item {
  position: relative;
  display: flex;
  align-items: stretch;
  gap: var(--bz-comp-timeline-inline-gap);
  color: var(--bz-color-text-tertiary);
}

/* ---- 色调：只切换 currentColor，节点/轴线继承，无字面色 ---- */
.bz-timeline-item--primary {
  color: var(--bz-color-action-primary);
}

.bz-timeline-item--success {
  color: var(--bz-color-status-success);
}

.bz-timeline-item--warning {
  color: var(--bz-color-status-warning);
}

.bz-timeline-item--danger {
  color: var(--bz-color-status-danger);
}

.bz-timeline-item--info {
  color: var(--bz-color-text-tertiary);
}

.bz-timeline-item__rail {
  position: relative;
  flex: 0 0 auto;
  width: var(--bz-comp-timeline-node-size);
}

.bz-timeline-item__tail {
  position: absolute;
  left: calc((var(--bz-comp-timeline-node-size) - var(--bz-comp-timeline-line-width)) / 2);
  top: var(--bz-comp-timeline-node-size);
  bottom: calc(var(--bz-comp-timeline-gap) * -1);
  width: var(--bz-comp-timeline-line-width);
  background: var(--bz-color-border-default);
}

/* 末条不再拖尾（EP is-last 同款，纯 CSS，不引入额外类） */
.bz-timeline-item:last-child .bz-timeline-item__tail {
  display: none;
}

.bz-timeline-item__node {
  position: relative;
  box-sizing: border-box;
  width: var(--bz-comp-timeline-node-size);
  height: var(--bz-comp-timeline-node-size);
  border: var(--bz-comp-timeline-line-width) solid currentColor;
  border-radius: var(--bz-radius-pill);
  background: currentColor;
  transition: background-color var(--bz-duration-fast) ease;
}

.bz-timeline-item--hollow .bz-timeline-item__node {
  background: var(--bz-color-surface-card);
}

.bz-timeline-item--large .bz-timeline-item__node {
  width: var(--bz-comp-timeline-node-size-large);
  height: var(--bz-comp-timeline-node-size-large);
}

.bz-timeline-item--large .bz-timeline-item__rail {
  width: var(--bz-comp-timeline-node-size-large);
}

.bz-timeline-item--large .bz-timeline-item__tail {
  left: calc(
    (var(--bz-comp-timeline-node-size-large) - var(--bz-comp-timeline-line-width)) / 2
  );
  top: var(--bz-comp-timeline-node-size-large);
}

.bz-timeline-item__main {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: var(--bz-space-inline-xs);
  flex: 1 1 auto;
  min-width: 0;
  padding-top: calc(
    (var(--bz-comp-timeline-node-size) - var(--bz-line-height-tight) * 1em) / 2
  );
}

.bz-timeline-item__timestamp {
  font-size: var(--bz-comp-timeline-timestamp-font-size);
  color: var(--bz-color-text-tertiary);
}

.bz-timeline-item__content {
  color: var(--bz-color-text-primary);
}

/* 降低动效偏好：节点不做背景过渡（与 BzStep 同款降级） */
@media (prefers-reduced-motion: reduce) {
  .bz-timeline-item__node {
    transition: none;
  }
}
</style>
