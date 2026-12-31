<script setup lang="ts">
/**
 * BzIcon · T-13 / S2-1
 * 字形渲染 BLOCKED_BY_EP-10-03：输出 data-blocked-by 标记，不引入任何图标库。
 * 密度：不接受 prop，随祖先 [data-bz-density] 继承（冻结口径 #10）。
 */
import { computed, onMounted, ref, watchEffect } from 'vue'
import { reportBzDiagnosticOnce, reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import type { BzIconProps } from './BzIcon.types.ts'

defineOptions({ name: 'BzIcon' })

const props = withDefaults(defineProps<BzIconProps>(), {
  name: undefined,
  size: undefined,
  label: undefined,
  decorative: true,
})

/** 挂起标记：字形库未定时始终输出，供扫描与告警 */
const BLOCKED_BY = 'EP-10-03'

const styleVars = computed<Record<string, string> | undefined>(() => {
  const size = props.size
  if (size === undefined || size === null || size === '') return undefined
  return { '--bz-icon-size': typeof size === 'number' ? `${size}px` : size }
})

watchEffect(() => {
  if (!import.meta.env.DEV) return
  if (props.decorative) return
  if (props.label && props.label.trim()) return
  reportBzDiagnosticOnce(
    'icon-missing-name',
    'BzIcon 以非装饰模式渲染但缺少 label，辅助技术无法命名该图标',
  )
})

const rootRef = ref<HTMLElement | null>(null)

// BZ-R02：挂载即上报（icon-only 场景下常常是页面上唯一挂载的 BZ 组件）
onMounted(() => {
  reportBzDiagnostics({ host: rootRef.value })
})
</script>

<template>
  <span
    ref="rootRef"
    class="bz-icon"
    :class="{ 'bz-icon--decorative': decorative }"
    :data-icon-name="name || undefined"
    :data-blocked-by="BLOCKED_BY"
    :aria-hidden="decorative ? 'true' : undefined"
    :role="decorative ? undefined : 'img'"
    :aria-label="decorative ? undefined : label"
    :style="styleVars"
  >
    <slot>{{ name }}</slot>
  </span>
</template>

<style>
.bz-icon {
  display: inline-flex;
  flex: none;
  align-items: center;
  justify-content: center;
  width: var(--bz-icon-size, var(--bz-comp-icon-size));
  height: var(--bz-icon-size, var(--bz-comp-icon-size));
  font-size: var(--bz-icon-size, var(--bz-comp-icon-size));
  line-height: var(--bz-line-height-tight);
}

.bz-icon--decorative {
  pointer-events: none;
}
</style>
