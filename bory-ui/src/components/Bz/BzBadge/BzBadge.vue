<script setup lang="ts">
/**
 * BzBadge · T-16
 * 纯自研薄壳，无第三方依赖；尺寸全部来自 --bz-comp-tag-* 与间距令牌，
 * 因此三档密度下徽章不会与宿主控件高度脱节。
 *
 * 无障碍：默认装饰（aria-hidden），因为"数字 3"本身没有信息量；
 * 需要朗读时由调用方给 label（此时输出 role="img"）。
 */
import { computed, onMounted, ref } from 'vue'
import { reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import type { BzBadgeProps } from './BzBadge.types.ts'

defineOptions({ name: 'BzBadge' })

const props = withDefaults(defineProps<BzBadgeProps>(), {
  value: undefined,
  max: 99,
  isDot: false,
  hidden: false,
  tone: 'danger',
  label: undefined,
})

const text = computed(() => {
  if (props.isDot || props.value === undefined || props.value === null) return ''
  if (typeof props.value === 'number' && props.value > props.max) return `${props.max}+`
  return String(props.value)
})

const visible = computed(() => !props.hidden && (props.isDot || text.value !== ''))

const rootRef = ref<HTMLElement | null>(null)

// BZ-R02：挂载即上报（host 取本组件根，局部密度容器不被误报为「未初始化」）
onMounted(() => {
  reportBzDiagnostics({ host: rootRef.value })
})
</script>

<template>
  <span ref="rootRef" class="bz-badge">
    <slot />
    <sup
      v-if="visible"
      class="bz-badge__content"
      :class="[`bz-badge__content--${tone}`, { 'bz-badge__content--dot': isDot }]"
      :role="label ? 'img' : undefined"
      :aria-label="label"
      :aria-hidden="label ? undefined : 'true'"
      >{{ text }}</sup
    >
  </span>
</template>

<style scoped>
.bz-badge {
  position: relative;
  display: inline-flex;
  align-items: center;
}

.bz-badge__content {
  position: absolute;
  top: 0;
  right: 0;
  box-sizing: border-box;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: var(--bz-comp-tag-height);
  height: var(--bz-comp-tag-height);
  padding: 0 var(--bz-space-inline-xs);
  border: var(--bz-border-width) solid var(--bz-color-text-inverse);
  border-radius: var(--bz-radius-pill);
  background: var(--bz-color-tone-bad-bg);
  color: var(--bz-color-text-inverse);
  font-family: var(--bz-font-family-sans);
  font-size: var(--bz-font-size-xs);
  line-height: var(--bz-line-height-tight);
  white-space: nowrap;
  transform: translate(var(--bz-space-inline-sm), calc(var(--bz-space-inline-sm) * -1));
  transition: background-color var(--bz-duration-fast) ease;
}

.bz-badge__content--danger {
  background: var(--bz-color-tone-bad-bg);
}

.bz-badge__content--primary {
  background: var(--bz-color-action-primary);
  color: var(--bz-color-action-primary-text);
}

.bz-badge__content--dot {
  min-width: var(--bz-space-inline-sm);
  width: var(--bz-space-inline-sm);
  height: var(--bz-space-inline-sm);
  padding: 0;
}
</style>
