<script setup lang="ts">
/**
 * BzSkeleton · 骨架屏（BZ-COMP2-feedback）
 * 无障碍：加载中 aria-busy + 骨架容器 aria-hidden；骨架与真内容 v-if 互斥，绝不双份共存。
 * 尺寸全部走 --bz-comp-skeleton-*（条高随密度三档，见 components.scss 追加块）。
 */
import { computed, onMounted, ref, useAttrs } from 'vue'
import { reportBzDiagnosticOnce, reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import type { BzSkeletonProps } from './BzSkeleton.types.ts'

defineOptions({ name: 'BzSkeleton', inheritAttrs: false })

const ROWS_MIN = 0
const ROWS_MAX = 64

const props = withDefaults(defineProps<BzSkeletonProps>(), {
  rows: 4,
  animated: false,
  loading: true,
  count: 1,
})

const attrs = useAttrs()
const rootRef = ref<HTMLElement | null>(null)

const rows = computed(() => {
  const raw = props.rows
  if (typeof raw !== 'number' || !Number.isFinite(raw) || raw < ROWS_MIN) {
    if (import.meta.env.DEV) {
      reportBzDiagnosticOnce(
        'skeleton-invalid-rows',
        `[BZ] BzSkeleton: rows 非法（收到 ${String(raw)}），已钳制为 ${ROWS_MIN}。rows 须为 0..${ROWS_MAX} 的数字。`,
      )
    }
    return ROWS_MIN
  }
  if (raw > ROWS_MAX) {
    if (import.meta.env.DEV) {
      reportBzDiagnosticOnce(
        'skeleton-invalid-rows',
        `[BZ] BzSkeleton: rows=${raw} 超过上限，已钳制为 ${ROWS_MAX}（防止一次性渲染打爆 DOM）。`,
      )
    }
    return ROWS_MAX
  }
  return Math.floor(raw)
})

const count = computed(() => {
  const raw = props.count
  if (typeof raw !== 'number' || !Number.isFinite(raw) || raw < 1) return 1
  return Math.min(Math.floor(raw), ROWS_MAX)
})

onMounted(() => {
  reportBzDiagnostics({ host: rootRef.value })
})
</script>

<template>
  <div
    ref="rootRef"
    class="bz-skeleton"
    :class="{ 'bz-skeleton--animated': animated }"
    :aria-busy="loading ? 'true' : undefined"
    v-bind="attrs"
  >
    <div v-if="loading" class="bz-skeleton__placeholder" aria-hidden="true">
      <slot name="template">
        <div v-for="group in count" :key="group" class="bz-skeleton__group">
          <span class="bz-skeleton__title" />
          <span v-for="line in rows" :key="line" class="bz-skeleton__line" />
        </div>
      </slot>
    </div>
    <slot v-else />
  </div>
</template>

<style scoped>
.bz-skeleton {
  font-family: var(--bz-font-family-sans);
}

.bz-skeleton__placeholder {
  display: flex;
  flex-direction: column;
}

.bz-skeleton__group {
  display: flex;
  flex-direction: column;
  gap: var(--bz-comp-skeleton-gap);
}

.bz-skeleton__group + .bz-skeleton__group {
  margin-block-start: var(--bz-comp-skeleton-gap);
}

.bz-skeleton__title,
.bz-skeleton__line {
  display: block;
  border-radius: var(--bz-comp-skeleton-radius);
  background: var(--bz-comp-skeleton-base);
}

.bz-skeleton__title {
  width: var(--bz-comp-skeleton-title-width);
  height: var(--bz-comp-skeleton-title-height);
}

.bz-skeleton__line {
  width: 100%;
  height: var(--bz-comp-skeleton-line-height);
}

/* 尾行收窄是骨架屏的通用视觉惯例（避免整屏等宽显得像表格） */
.bz-skeleton__line:last-of-type {
  width: var(--bz-comp-skeleton-line-tail-width);
}

.bz-skeleton--animated .bz-skeleton__title,
.bz-skeleton--animated .bz-skeleton__line {
  background: linear-gradient(
    90deg,
    var(--bz-comp-skeleton-base),
    var(--bz-comp-skeleton-shine),
    var(--bz-comp-skeleton-base)
  );
  background-size: 200% 100%;
  animation: bz-skeleton-flow var(--bz-comp-skeleton-duration) ease-in-out infinite;
}

@keyframes bz-skeleton-flow {
  from {
    background-position: 200% 0;
  }
  to {
    background-position: -200% 0;
  }
}

@media (prefers-reduced-motion: reduce) {
  .bz-skeleton--animated .bz-skeleton__title,
  .bz-skeleton--animated .bz-skeleton__line {
    animation: none;
  }
}
</style>
