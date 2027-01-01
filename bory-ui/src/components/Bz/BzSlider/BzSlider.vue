<!--
  BzSlider · BZ 基础件（EP el-slider 替代）
  · 语义：role="slider" + aria-valuemin/max/now/valuetext/orientation；range 为两个独立 slider
  · 键盘：←/↓ 减 step，→/↑ 加 step（EP 习惯保留，方向轴为水平），PageUp/PageDown 走 (max-min)/10，
    Home/End 直达极值；每个键位均有行为测试
  · 指针：Pointer Events，优先 setPointerCapture（原生控件能力缺失时回落 window 监听），
    拖拽中 update:modelValue 与 aria-valuenow 实时同步，pointerup 才 emit change
  · 定位全部走百分比 + CSS 自定义属性注入，无 px 字面值（门禁 §3.1/§3.2）
  · 0 用量不实现：show-input / show-stops / 垂直方向 / marks 标签文案（见批次报告映射表）
-->
<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, useAttrs, watch } from 'vue'
import { reportBzDiagnosticOnce, reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import { normalizeSliderValue, percentOfValue, valueFromRatio } from '../_internal/slider-math.ts'
import { useBzFormItemContext } from '../_internal/formContext.ts'
import type { BzSliderProps, BzSliderEmits, BzSliderValue } from './BzSlider.types.ts'

defineOptions({ name: 'BzSlider', inheritAttrs: false })

const props = withDefaults(defineProps<BzSliderProps>(), {
  modelValue: 0,
  min: 0,
  max: 100,
  step: 1,
  range: false,
  disabled: false,
  marks: () => [],
  ariaLabel: undefined,
})

const emit = defineEmits<BzSliderEmits>()

const attrs = useAttrs()
const rootRef = ref<HTMLElement | null>(null)
const runwayRef = ref<HTMLElement | null>(null)
const handleRefs = ref<(HTMLElement | null)[]>([])

function setHandleRef(index: number, el: unknown): void {
  handleRefs.value[index] = (el as HTMLElement | null) ?? null
}

function normalizeOne(value: unknown): number {
  const n = typeof value === 'number' && Number.isFinite(value) ? value : Number.NaN
  return normalizeSliderValue(n, props.min, props.max, props.step)
}

function initInner(): number[] {
  if (props.range) {
    const list = Array.isArray(props.modelValue) ? props.modelValue : [props.modelValue, props.modelValue]
    const a = normalizeOne(list[0])
    const b = normalizeOne(list[1] ?? list[0])
    return a <= b ? [a, b] : [b, a]
  }
  const single = Array.isArray(props.modelValue) ? props.modelValue[0] : props.modelValue
  return [normalizeOne(single)]
}

const inner = ref<number[]>(initInner())

watch(
  () => [props.modelValue, props.range, props.min, props.max, props.step] as const,
  () => {
    if (drag.value) return
    inner.value = initInner()
  },
  { deep: true },
)

const formItem = useBzFormItemContext()
/** <BzForm disabled> 整表禁用必须下发（form-state-registry 判据 C 的并集表达式） */
const effectiveDisabled = computed(() => props.disabled || (formItem?.disabled.value ?? false))
/** 错误/提示文案经 aria-describedby 关联到滑块本体 */
const describedBy = computed(() => formItem?.describedBy.value)

const handleLabels = computed<string[]>(() => {
  const label = props.ariaLabel
  if (Array.isArray(label)) return [label[0] ?? '', label[1] ?? '']
  if (typeof label === 'string' && label) {
    return props.range ? [`${label}（下限）`, `${label}（上限）`] : [label]
  }
  return props.range ? ['', ''] : ['']
})

const markPercents = computed<number[]>(() =>
  (props.marks ?? [])
    .filter((m) => Number.isFinite(m) && m >= props.min && m <= props.max)
    .map((m) => percentOfValue(m, props.min, props.max)),
)

const handlePercents = computed<number[]>(() =>
  inner.value.map((v) => percentOfValue(v, props.min, props.max)),
)

const fillStyle = computed<Record<string, string>>(() => {
  const percents = handlePercents.value
  const start = props.range ? percents[0] : 0
  const size = props.range ? percents[1] - percents[0] : percents[0]
  return {
    '--bz-slider-fill-start': `${start}%`,
    '--bz-slider-fill-size': `${Math.max(size, 0)}%`,
  }
})

function handleStyle(index: number): Record<string, string> {
  return { '--bz-slider-handle-pos': `${handlePercents.value[index] ?? 0}%` }
}

function markStyle(percent: number): Record<string, string> {
  return { '--bz-slider-mark-pos': `${percent}%` }
}

function output(): BzSliderValue {
  return props.range ? [inner.value[0], inner.value[1]] : inner.value[0]
}

/** 写值（含 range 互钳）；变化时 emit update，commit=true 时补发 change */
function applyValue(index: number, raw: number, commit: boolean): void {
  if (effectiveDisabled.value) return
  let next = normalizeSliderValue(raw, props.min, props.max, props.step)
  if (props.range && index === 0) next = Math.min(next, inner.value[1])
  if (props.range && index === 1) next = Math.max(next, inner.value[0])
  if (next === inner.value[index]) return
  const list = [...inner.value]
  list[index] = next
  inner.value = list
  emit('update:modelValue', output())
  if (commit) emit('change', output())
}

function valueAtClientX(clientX: number): number | null {
  const runway = runwayRef.value
  if (!runway || !Number.isFinite(clientX)) return null
  const rect = runway.getBoundingClientRect()
  if (!rect.width) return null
  return valueFromRatio((clientX - rect.left) / rect.width, props.min, props.max, props.step)
}

/* ---------------- 指针拖拽 ----------------
   · setPointerCapture 尽力而为：成功时浏览器把后续指针事件重定向到柄（指针移出轨道也不丢事件）；
   · 监听统一挂在 window：真实浏览器中指针事件沿捕获树冒泡直达 window，jsdom 合成事件不冒泡到
     window，故测试直接在 window 上派发 move/up（见 bz-slider.spec.ts）。 */

const drag = ref<{ index: number; pointerId?: number } | null>(null)
let capturedHandle: HTMLElement | null = null

function nearestHandle(value: number): number {
  if (!props.range) return 0
  return Math.abs(value - inner.value[0]) <= Math.abs(value - inner.value[1]) ? 0 : 1
}

function onMove(event: Event): void {
  if (!drag.value) return
  const value = valueAtClientX((event as PointerEvent).clientX)
  if (value !== null) applyValue(drag.value.index, value, false)
}

function onUp(): void {
  if (!drag.value) return
  detachDrag()
  emit('change', output())
}

function detachDrag(): void {
  const current = drag.value
  if (!current) return
  window.removeEventListener('pointermove', onMove)
  window.removeEventListener('pointerup', onUp)
  window.removeEventListener('pointercancel', onUp)
  if (capturedHandle && current.pointerId !== undefined) {
    try {
      capturedHandle.releasePointerCapture(current.pointerId)
    } catch {
      // 指针已自然释放，忽略
    }
  }
  capturedHandle = null
  drag.value = null
}

function onPointerDown(event: Event): void {
  if (effectiveDisabled.value) return
  const pointer = event as PointerEvent
  if (pointer.button !== undefined && pointer.button !== 0) return
  const value = valueAtClientX(pointer.clientX)
  if (value === null || !runwayRef.value) return
  event.preventDefault()
  const index = nearestHandle(value)
  applyValue(index, value, false)
  drag.value = { index, pointerId: pointer.pointerId }
  const handleEl = handleRefs.value[index]
  if (
    handleEl &&
    typeof handleEl.setPointerCapture === 'function' &&
    pointer.pointerId !== undefined
  ) {
    try {
      handleEl.setPointerCapture(pointer.pointerId)
      capturedHandle = handleEl
    } catch {
      capturedHandle = null
    }
  }
  window.addEventListener('pointermove', onMove)
  window.addEventListener('pointerup', onUp)
  window.addEventListener('pointercancel', onUp)
}

/* ---------------- 键盘 ---------------- */

function onHandleKeydown(index: number, event: Event): void {
  if (effectiveDisabled.value) return
  const key = (event as KeyboardEvent).key
  const span = props.max - props.min
  const bigStep = span / 10
  const current = inner.value[index]
  let next: number
  switch (key) {
    case 'ArrowRight':
    case 'ArrowUp':
      next = current + props.step
      break
    case 'ArrowLeft':
    case 'ArrowDown':
      next = current - props.step
      break
    case 'PageUp':
      next = current + bigStep
      break
    case 'PageDown':
      next = current - bigStep
      break
    case 'Home':
      next = props.min
      break
    case 'End':
      next = props.max
      break
    default:
      return
  }
  event.preventDefault()
  applyValue(index, next, true)
}

/* ---------------- 生命周期与诊断 ---------------- */

onMounted(() => {
  if (import.meta.env.DEV && !handleLabels.value.some((label) => label.length > 0)) {
    reportBzDiagnosticOnce(
      'slider-missing-name',
      '[BZ] BzSlider 缺少可访问名称：必须提供 ariaLabel（range 时可传 [下柄名, 上柄名]），否则读屏只能读出「滑块」。',
    )
  }
  reportBzDiagnostics({ host: rootRef.value })
})

onBeforeUnmount(() => {
  detachDrag()
})
</script>

<template>
  <div
    ref="rootRef"
    class="bz-slider"
    :class="{ 'bz-slider--disabled': effectiveDisabled }"
    v-bind="attrs"
  >
    <div
      ref="runwayRef"
      class="bz-slider__runway"
      @pointerdown="onPointerDown"
    >
      <span class="bz-slider__fill" :style="fillStyle" />
      <span
        v-for="(percent, i) in markPercents"
        :key="`mark-${i}`"
        class="bz-slider__mark"
        :style="markStyle(percent)"
        aria-hidden="true"
      />
      <span
        v-for="(value, i) in inner"
        :key="`handle-${i}`"
        :ref="(el) => setHandleRef(i, el)"
        class="bz-slider__handle"
        role="slider"
        aria-orientation="horizontal"
        :tabindex="effectiveDisabled ? -1 : 0"
        :aria-label="handleLabels[i]"
        :aria-valuemin="String(min)"
        :aria-valuemax="String(max)"
        :aria-valuenow="String(value)"
        :aria-valuetext="String(value)"
        :aria-disabled="effectiveDisabled ? 'true' : undefined"
        :aria-describedby="describedBy"
        :style="handleStyle(i)"
        @keydown="onHandleKeydown(i, $event)"
      />
    </div>
  </div>
</template>

<style scoped>
.bz-slider {
  display: flex;
  align-items: center;
  width: 100%;
  height: var(--bz-comp-slider-hit-height);
  padding: 0 var(--bz-comp-slider-gutter);
  box-sizing: border-box;
  font-family: var(--bz-font-family-sans);
}

.bz-slider__runway {
  position: relative;
  flex: 1 1 auto;
  height: var(--bz-comp-slider-rail-height);
  border-radius: var(--bz-radius-pill);
  background: var(--bz-comp-slider-rail-bg);
  cursor: pointer;
  touch-action: none;
}

.bz-slider__fill {
  position: absolute;
  top: 0;
  bottom: 0;
  left: var(--bz-slider-fill-start, 0%);
  width: var(--bz-slider-fill-size, 0%);
  border-radius: inherit;
  background: var(--bz-comp-slider-fill-bg);
}

.bz-slider__mark {
  position: absolute;
  top: 50%;
  left: var(--bz-slider-mark-pos, 0%);
  width: var(--bz-comp-slider-mark-size);
  height: calc(var(--bz-comp-slider-rail-height) + var(--bz-comp-slider-mark-size));
  border-radius: var(--bz-radius-pill);
  background: var(--bz-comp-slider-mark-bg);
  transform: translate(-50%, -50%);
}

.bz-slider__handle {
  position: absolute;
  top: 50%;
  left: var(--bz-slider-handle-pos, 0%);
  width: var(--bz-comp-slider-handle-size);
  height: var(--bz-comp-slider-handle-size);
  border: var(--bz-border-width) solid var(--bz-comp-slider-handle-border);
  border-radius: var(--bz-radius-pill);
  background: var(--bz-comp-slider-handle-bg);
  box-sizing: border-box;
  transform: translate(-50%, -50%);
  cursor: grab;
  transition:
    box-shadow var(--bz-duration-fast) ease,
    border-color var(--bz-duration-fast) ease;
}

.bz-slider__handle:hover {
  border-color: var(--bz-color-action-primary-hover);
}

.bz-slider__handle:focus-visible {
  outline: var(--bz-comp-focus-ring-width) solid var(--bz-comp-focus-border-color);
  outline-offset: var(--bz-comp-focus-ring-offset);
}

/* 禁用只改颜色与光标，不改盒高（门禁 §3.9） */
.bz-slider--disabled {
  opacity: var(--bz-comp-disabled-opacity);
  cursor: var(--bz-comp-disable-cursor);
}

.bz-slider--disabled .bz-slider__runway,
.bz-slider--disabled .bz-slider__handle {
  cursor: var(--bz-comp-disable-cursor);
}

@media (prefers-reduced-motion: reduce) {
  .bz-slider__handle {
    transition: none;
  }
}
</style>
