<!--
  BzSteps · 步骤条父件（对照 EP el-steps，实测用法见 BZ-COMP/steps-timeline.md 普查表）
  职责：active 钳制与下发、direction/align-center/space 容器语义、按 DOM 顺序维护子件索引。
  顺序权威：子件 li 在文档流中的真实位置（compareDocumentPosition），与注册先后无关，
  因此 v-if / v-for 重排 / 异步填充都不会让索引错乱。
-->
<script setup lang="ts">
import { computed, onMounted, onUpdated, ref, useAttrs, watch } from 'vue'
import { reportBzDiagnosticOnce, reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import {
  bzStepsSpaceToVar,
  clampBzStepsActive,
  provideBzStepsContext,
  type BzStepRegistration,
} from '../_internal/stepsContext.ts'
import type { BzStepsProps } from './BzSteps.types.ts'

defineOptions({ name: 'BzSteps', inheritAttrs: false })

const props = withDefaults(defineProps<BzStepsProps>(), {
  active: 0,
  direction: 'horizontal',
  finishStatus: 'finish',
  alignCenter: false,
  space: undefined,
})

const attrs = useAttrs()
const rootRef = ref<HTMLElement | null>(null)

/** 注册表（非响应式）与按 DOM 顺序排好的 uid 序列（响应式，驱动子件重算） */
const registrations: BzStepRegistration[] = []
const order = ref<number[]>([])

function compareByDom(a: BzStepRegistration, b: BzStepRegistration): number {
  const elA = a.getEl()
  const elB = b.getEl()
  if (elA === elB) return 0
  if (!elA) return 1
  if (!elB) return -1
  // eslint-disable-next-line no-bitwise
  return elA.compareDocumentPosition(elB) & Node.DOCUMENT_POSITION_FOLLOWING ? -1 : 1
}

function resort(): void {
  order.value = [...registrations].sort(compareByDom).map((reg) => reg.uid)
}

function register(reg: BzStepRegistration): () => void {
  registrations.push(reg)
  resort()
  return () => {
    const i = registrations.indexOf(reg)
    if (i >= 0) registrations.splice(i, 1)
    resort()
  }
}

function indexOf(uid: number): number {
  return order.value.indexOf(uid)
}

const count = computed(() => order.value.length)
const active = computed(() => clampBzStepsActive(props.active, count.value))
const spaceVar = computed(() => bzStepsSpaceToVar(props.space))
const spaced = computed(() => spaceVar.value !== undefined)
/** space 只允许落成 --bz-comp-steps-space 自定义属性（数字→em 换算在纯函数里完成） */
const rootStyle = computed<Record<string, string> | undefined>(() =>
  spaceVar.value === undefined ? undefined : { '--bz-comp-steps-space': spaceVar.value },
)

function checkActiveRange(): void {
  if (!import.meta.env.DEV) return
  if (!Number.isFinite(props.active) || props.active < 0 || props.active > count.value) {
    reportBzDiagnosticOnce(
      'steps-active-out-of-range',
      `[BZ] BzSteps active=${props.active} 越界（有效范围 0..${count.value}），` +
        `已按钳制值 ${active.value} 渲染。请检查步骤数与流程状态是否同步。`,
    )
  }
}

provideBzStepsContext({
  active,
  count,
  direction: computed(() => props.direction),
  alignCenter: computed(() => props.alignCenter),
  finishStatus: computed(() => props.finishStatus),
  spaced,
  register,
  indexOf,
})

onMounted(() => {
  resort()
  checkActiveRange()
  reportBzDiagnostics({ host: rootRef.value })
})

// keyed 重排不触发子件 mount/unmount，但会先于父件 updated 完成 DOM patch，
// 这里在补丁后重排，索引即跟随新的文档顺序。
onUpdated(() => {
  resort()
  checkActiveRange()
})

watch([() => props.active, count], checkActiveRange)
</script>

<template>
  <ol
    ref="rootRef"
    class="bz-steps"
    :class="{
      'bz-steps--vertical': direction === 'vertical',
      'bz-steps--align-center': alignCenter,
    }"
    :style="rootStyle"
    v-bind="attrs"
  >
    <slot />
  </ol>
</template>

<style scoped>
.bz-steps {
  display: flex;
  align-items: flex-start;
  margin: 0;
  padding: 0;
  list-style: none;
  font-family: var(--bz-font-family-sans);
  font-size: var(--bz-comp-control-font-size);
  line-height: var(--bz-line-height-tight);
}

.bz-steps--vertical {
  flex-direction: column;
}

.bz-steps--align-center {
  text-align: center;
}
</style>
