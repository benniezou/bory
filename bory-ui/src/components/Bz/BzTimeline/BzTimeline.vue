<!--
  BzTimeline · 时间轴父件（对照 EP el-timeline）
  实测调用点除 class/style/v-if 外无语义 prop（reverse 用量 0，不支持；
  顺序反转请用数据反转，保证 DOM 顺序 = 读屏顺序，理由见交付报告）。
  子件之间无索引/状态推导，因此不需要 injection context（与 BzSteps 不同，报告有说明）。
-->
<script setup lang="ts">
import { onMounted, ref, useAttrs } from 'vue'
import { reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import type { BzTimelineProps } from './BzTimeline.types.ts'

defineOptions({ name: 'BzTimeline', inheritAttrs: false })

withDefaults(defineProps<BzTimelineProps>(), {
  ariaLabel: undefined,
})

const attrs = useAttrs()
const rootRef = ref<HTMLElement | null>(null)

onMounted(() => {
  reportBzDiagnostics({ host: rootRef.value })
})
</script>

<template>
  <ul ref="rootRef" class="bz-timeline" :aria-label="ariaLabel" v-bind="attrs">
    <slot />
  </ul>
</template>

<style scoped>
.bz-timeline {
  display: flex;
  flex-direction: column;
  margin: 0;
  padding: 0;
  list-style: none;
  gap: var(--bz-comp-timeline-gap);
  font-family: var(--bz-font-family-sans);
  font-size: var(--bz-comp-control-font-size);
  line-height: var(--bz-line-height-tight);
}
</style>
