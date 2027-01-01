<!--
  BzStep · 步骤条子件（对照 EP el-step）
  状态来源：显式 status > 父件按「DOM 顺序索引 vs active」推导（EP 语义）。
  无障碍：li 承载有序列表语义；当前步 aria-current="step"；状态用隐藏文案
  （bz-step__state）朗读，禁止只靠颜色区分完成/失败。
  EP 的 icon prop 与 #icon 插槽实测零用量，不支持（理由见交付报告普查表）。
-->
<script setup lang="ts">
import { computed, getCurrentInstance, onBeforeUnmount, onMounted, ref, useAttrs, useSlots } from 'vue'
import { reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import {
  BZ_STEP_STATUS_LABEL,
  resolveBzStepStatus,
  useBzStepsContext,
} from '../_internal/stepsContext.ts'
import type { BzStepProps } from './BzStep.types.ts'

defineOptions({ name: 'BzStep', inheritAttrs: false })

const props = withDefaults(defineProps<BzStepProps>(), {
  title: undefined,
  description: undefined,
  status: undefined,
})

const attrs = useAttrs()
const slots = useSlots()
const rootRef = ref<HTMLElement | null>(null)
const instance = getCurrentInstance()
const uid = instance?.uid ?? -1
const ctx = useBzStepsContext()
let unregister: (() => void) | null = null

const index = computed(() => (ctx ? ctx.indexOf(uid) : 0))
const count = computed(() => (ctx ? ctx.count.value : 1))
const status = computed(() =>
  ctx
    ? resolveBzStepStatus({
        index: index.value,
        active: ctx.active.value,
        count: count.value,
        finishStatus: ctx.finishStatus.value,
        explicit: props.status,
      })
    : props.status ?? 'wait', // 独立使用无流程上下文：不做位置推导，缺省 wait
)
const isLast = computed(() => index.value >= count.value - 1)
const hasDescription = computed(
  () => Boolean(props.description) || Boolean(slots.description),
)

const classes = computed(() => [
  'bz-step',
  `bz-step--${status.value}`,
  {
    'bz-step--vertical': ctx?.direction.value === 'vertical',
    'bz-step--center': ctx?.alignCenter.value ?? false,
    'bz-step--spaced': ctx?.spaced.value ?? false,
    'bz-step--last': isLast.value,
  },
])

const ariaCurrent = computed(() => (ctx && status.value === 'process' ? 'step' : undefined))
const nodeMarker = computed(() => {
  if (status.value === 'success') return '✓'
  if (status.value === 'error') return '✕'
  return String(index.value >= 0 ? index.value + 1 : 1)
})
const statusLabel = computed(() => BZ_STEP_STATUS_LABEL[status.value])

onMounted(() => {
  if (ctx && instance) {
    unregister = ctx.register({
      uid: instance.uid,
      getEl: () => rootRef.value,
    })
  }
  reportBzDiagnostics({ host: rootRef.value })
})

onBeforeUnmount(() => {
  unregister?.()
  unregister = null
})
</script>

<template>
  <li
    ref="rootRef"
    :class="classes"
    :data-status="status"
    :aria-current="ariaCurrent"
    v-bind="attrs"
  >
    <span class="bz-step__node" aria-hidden="true">{{ nodeMarker }}</span>
    <span class="bz-step__connector" aria-hidden="true" />
    <div class="bz-step__content">
      <span class="bz-step__title"><slot name="title">{{ title }}</slot></span>
      <span class="bz-step__state">{{ statusLabel }}</span>
      <span v-if="hasDescription" class="bz-step__description">
        <slot name="description">{{ description }}</slot>
      </span>
    </div>
  </li>
</template>

<style scoped>
.bz-step {
  position: relative;
  display: flex;
  flex: 1 1 0;
  align-items: flex-start;
  gap: var(--bz-comp-steps-title-gap);
  min-width: 0;
  color: var(--bz-color-text-tertiary);
}

/* ---- 节点圆环：颜色全部来自状态令牌，描边用 currentColor ---- */
.bz-step__node {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex: 0 0 auto;
  z-index: 1;
  box-sizing: border-box;
  width: var(--bz-comp-steps-node-size);
  height: var(--bz-comp-steps-node-size);
  border: var(--bz-comp-steps-line-width) solid currentColor;
  border-radius: var(--bz-radius-pill);
  background: var(--bz-color-surface-card);
  font-size: var(--bz-comp-control-font-size);
  line-height: var(--bz-line-height-tight);
  font-variant-numeric: tabular-nums;
  transition: color var(--bz-duration-fast) ease;
}

.bz-step__content {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: var(--bz-comp-steps-title-gap);
  min-width: 0;
}

.bz-step__title {
  color: var(--bz-color-text-secondary);
}

.bz-step__description {
  font-size: var(--bz-comp-steps-desc-font-size);
  color: var(--bz-color-text-tertiary);
}

/* 状态文案：视觉隐藏、读屏可达（颜色不是唯一通道） */
.bz-step__state {
  position: absolute;
  width: 1em;
  height: 1em;
  margin: -1em 0 0 0;
  padding: 0;
  overflow: hidden;
  clip-path: inset(50%);
  white-space: nowrap;
  border: 0;
}

/* ---- 连接轴：横向延伸到右缘；纵向由 --vertical 分支改为向下 ---- */
.bz-step__connector {
  position: absolute;
  top: calc((var(--bz-comp-steps-node-size) - var(--bz-comp-steps-line-width)) / 2);
  left: calc(var(--bz-comp-steps-node-size) + var(--bz-comp-steps-title-gap));
  right: 0;
  height: var(--bz-comp-steps-line-width);
  background: currentColor;
}

.bz-step--last .bz-step__connector {
  display: none;
}

/* ---- 状态着色（描边/数字用 currentColor，标题随状态提亮） ---- */
.bz-step--wait .bz-step__node {
  color: var(--bz-color-text-tertiary);
}

.bz-step--process .bz-step__node {
  color: var(--bz-color-action-primary);
}

.bz-step--process .bz-step__title {
  color: var(--bz-color-text-primary);
}

.bz-step--finish .bz-step__node {
  color: var(--bz-color-action-primary);
}

.bz-step--success .bz-step__node {
  color: var(--bz-color-status-success);
}

.bz-step--error .bz-step__node {
  color: var(--bz-color-status-danger);
}

/* ---- 方向 / 对齐 / 间距（space 走 --bz-comp-steps-space，组件源码零 px 字面值） ---- */
.bz-step--vertical {
  padding-bottom: var(--bz-comp-steps-gap);
}

.bz-step--vertical .bz-step__connector {
  top: var(--bz-comp-steps-node-size);
  bottom: 0;
  left: calc((var(--bz-comp-steps-node-size) - var(--bz-comp-steps-line-width)) / 2);
  right: auto;
  width: var(--bz-comp-steps-line-width);
  height: auto;
}

.bz-step--spaced {
  flex: 0 0 var(--bz-comp-steps-space);
}

.bz-step--vertical.bz-step--spaced {
  flex: 0 0 auto;
  padding-bottom: var(--bz-comp-steps-space);
}

.bz-step--center {
  flex-direction: column;
  align-items: center;
}

.bz-step--center .bz-step__content {
  align-items: center;
}

/* 降低动效偏好：节点状态色不做过渡（BzButton spinner 同款降级策略） */
@media (prefers-reduced-motion: reduce) {
  .bz-step__node {
    transition: none;
  }
}
</style>
