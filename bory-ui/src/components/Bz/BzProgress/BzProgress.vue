<script setup lang="ts">
/**
 * BzProgress · line 进度条（BZ-COMP2-feedback）
 * 纯逻辑（clamp/状态/em 换算/色解析/格式化）单源在 _internal/progressMath.ts；
 * 本文件只做渲染与无障碍接线。circle/dashboard 现网 0 用量，不提供（见契约注释）。
 */
import { computed, onMounted, ref, useAttrs, watch } from 'vue'
import { reportBzDiagnosticOnce, reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import {
  bzStrokePxToEm,
  deriveBzProgressStatus,
  formatBzProgressText,
  normalizeBzProgress,
  normalizeBzProgressDuration,
  resolveBzProgressColor,
} from '../_internal/progressMath.ts'
import type { BzProgressProps } from './BzProgress.types.ts'

defineOptions({ name: 'BzProgress', inheritAttrs: false })

const props = withDefaults(defineProps<BzProgressProps>(), {
  status: undefined,
  label: undefined,
  strokeWidth: undefined,
  showText: true,
  textInside: false,
  format: undefined,
  color: undefined,
  indeterminate: false,
  striped: false,
  stripedFlow: false,
  duration: undefined,
})

const attrs = useAttrs()
const rootRef = ref<HTMLElement | null>(null)

const normalized = computed(() => normalizeBzProgress(props.percentage))
/** 钳制后的百分比（0..100 有限数），所有展示/无障碍/派生都只读它 */
const clamped = computed(() => normalized.value.percentage)
const status = computed(() => deriveBzProgressStatus(clamped.value, props.status))
const text = computed(() => formatBzProgressText(clamped.value, props.format))
/** 可访问名称：label 优先，缺省回落百分比文本（保证 progressbar 永远有名） */
const ariaLabel = computed(() => props.label ?? text.value)

const barStyle = computed(() => (props.indeterminate ? undefined : { width: `${clamped.value}%` }))

const rootStyle = computed(() => {
  const out: Record<string, string> = {}
  const stroke = bzStrokePxToEm(props.strokeWidth)
  if (stroke) out['--bz-progress-stroke'] = stroke
  const color = resolveBzProgressColor(props.color, clamped.value)
  if (color) out['--bz-progress-color'] = color
  const duration = normalizeBzProgressDuration(props.duration)
  if (duration) out['--bz-progress-duration'] = `${duration}s`
  return Object.keys(out).length ? out : undefined
})

// BZ-R02：挂载即上报
onMounted(() => {
  reportBzDiagnostics({ host: rootRef.value })
})

// DEV 响亮诊断：非法 percentage 绝不静默（同一 code 每进程一次，见 diagnostics.ts）
watch(
  () => props.percentage,
  (raw) => {
    if (import.meta.env.DEV && !normalizeBzProgress(raw).ok) {
      reportBzDiagnosticOnce(
        'progress-invalid-percentage',
        '[BZ] BzProgress: percentage 非有限数（收到 ' + String(raw) + '），已回落 0%。请传 number。',
      )
    }
  },
  { immediate: true },
)

watch(
  () => props.label,
  (label) => {
    if (import.meta.env.DEV && !label) {
      reportBzDiagnosticOnce(
        'progress-missing-name',
        '[BZ] BzProgress: 未提供 label，progressbar 可访问名称回落为百分比文本；'
          + '多进度条并存时请显式给 label（可访问名称）。',
      )
    }
  },
  { immediate: true },
)
</script>

<template>
  <div
    ref="rootRef"
    class="bz-progress"
    :class="{
      'bz-progress--text-inside': textInside,
      'bz-progress--indeterminate': indeterminate,
    }"
    role="progressbar"
    :aria-valuenow="clamped"
    aria-valuemin="0"
    aria-valuemax="100"
    :aria-label="ariaLabel"
    :aria-busy="indeterminate ? 'true' : undefined"
    :style="rootStyle"
    v-bind="attrs"
  >
    <div class="bz-progress__track">
      <div
        class="bz-progress__bar"
        :class="[
          status ? `bz-progress__bar--${status}` : undefined,
          {
            'bz-progress__bar--striped': striped,
            'bz-progress__bar--flow': striped && stripedFlow,
          },
        ]"
        :style="barStyle"
      >
        <span v-if="showText && textInside" class="bz-progress__text" aria-hidden="true">{{
          text
        }}</span>
      </div>
    </div>
    <span v-if="showText && !textInside" class="bz-progress__text" aria-hidden="true">{{
      text
    }}</span>
  </div>
</template>

<style scoped>
.bz-progress {
  display: flex;
  align-items: center;
  gap: var(--bz-comp-progress-text-gap);
  font-family: var(--bz-font-family-sans);
}

.bz-progress__track {
  position: relative;
  flex: 1;
  height: var(--bz-progress-stroke, var(--bz-comp-progress-height));
  border-radius: var(--bz-comp-progress-radius);
  background: var(--bz-comp-progress-track-bg);
  overflow: hidden;
}

.bz-progress__bar {
  position: relative;
  height: 100%;
  width: 0;
  border-radius: inherit;
  background: var(--bz-progress-color, var(--bz-comp-progress-bar-bg));
  transition: width var(--bz-duration-base) ease;
}

.bz-progress__bar--success {
  background: var(--bz-progress-color, var(--bz-comp-progress-bar-success));
}

.bz-progress__bar--exception {
  background: var(--bz-progress-color, var(--bz-comp-progress-bar-exception));
}

.bz-progress__bar--warning {
  background: var(--bz-progress-color, var(--bz-comp-progress-bar-warning));
}

.bz-progress__bar--striped {
  background-image: repeating-linear-gradient(
    45deg,
    var(--bz-comp-progress-stripe-color) 25%,
    transparent 25%,
    transparent 50%,
    var(--bz-comp-progress-stripe-color) 50%,
    var(--bz-comp-progress-stripe-color) 75%,
    transparent 75%,
    transparent
  );
  background-size: var(--bz-comp-progress-stripe-size) var(--bz-comp-progress-stripe-size);
}

.bz-progress__bar--flow {
  animation: bz-progress-flow var(--bz-progress-duration, var(--bz-comp-progress-duration)) linear
    infinite;
}

.bz-progress--indeterminate .bz-progress__bar {
  width: var(--bz-comp-progress-indeterminate-width);
  animation: bz-progress-indeterminate var(--bz-progress-duration, var(--bz-comp-progress-duration))
    ease-in-out infinite;
}

.bz-progress__text {
  flex: 0 0 auto;
  font-size: var(--bz-comp-control-font-size);
  line-height: var(--bz-line-height-tight);
  color: var(--bz-comp-progress-text-color);
  font-variant-numeric: tabular-nums;
}

/* text-inside：文本叠在条上，读屏侧由 progressbar 语义播报，文本保持 aria-hidden 不重复 */
.bz-progress--text-inside .bz-progress__bar .bz-progress__text {
  position: absolute;
  inset: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--bz-comp-progress-text-color-inside);
  font-size: var(--bz-comp-progress-text-inside-font-size);
}

@keyframes bz-progress-flow {
  from {
    background-position: 0 0;
  }
  to {
    background-position: var(--bz-comp-progress-stripe-distance) 0;
  }
}

@keyframes bz-progress-indeterminate {
  0% {
    transform: translateX(-100%);
  }
  50% {
    transform: translateX(150%);
  }
  100% {
    transform: translateX(400%);
  }
}

@media (prefers-reduced-motion: reduce) {
  .bz-progress__bar {
    transition: none;
  }
  .bz-progress__bar--flow,
  .bz-progress--indeterminate .bz-progress__bar {
    animation: none;
  }
}
</style>
