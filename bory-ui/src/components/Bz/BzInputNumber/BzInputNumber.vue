<script setup lang="ts">
/**
 * BzInputNumber · T-17
 * 尺寸：control height + control padding-x（与 BzInput / BzButton 同一权威，随密度三档变化）。
 * 不引入 el-input-number，也不接受 density prop。
 */
import { computed, onMounted, ref, watch } from 'vue'
import { reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import { nextBzId } from '../_internal/id.ts'
import { useBzFormItemContext } from '../_internal/formContext.ts'
import type { BzInputNumberEmits, BzInputNumberProps } from './BzInputNumber.types.ts'

defineOptions({ name: 'BzInputNumber' })

const props = withDefaults(defineProps<BzInputNumberProps>(), {
  modelValue: null,
  min: undefined,
  max: undefined,
  step: 1,
  precision: undefined,
  disabled: false,
  readonly: false,
  controls: true,
  invalid: false,
  id: undefined,
  name: undefined,
  placeholder: undefined,
  ariaLabel: undefined,
})

const emit = defineEmits<BzInputNumberEmits>()

/** 禁用继承：props.disabled 与祖先 <BzForm disabled> / <BzFormItem> 上下文取并集（与 BzInput 同一权威） */
const formItem = useBzFormItemContext()
const effectiveDisabled = computed(() => props.disabled || (formItem?.disabled.value ?? false))

/** 校验态继承：<BzFormItem> 校验失败时控件必须描红并暴露 aria-invalid（与 BzInput 同一权威） */
const effectiveInvalid = computed(() => props.invalid || (formItem?.invalid.value ?? false))

/** 文案关联：错误/提示（errorId + hintId）必须被 aria-describedby 引用，否则读屏读不到错在哪 */
const describedBy = computed(() => formItem?.describedBy.value)

const fallbackId = nextBzId('bz-input-number')
const inputId = computed(() => props.id ?? fallbackId)
const text = ref('')
const rootRef = ref<HTMLElement | null>(null)

// BZ-R02：挂载即上报（host 取本组件根，局部密度容器不被误报为「未初始化」）
onMounted(() => {
  reportBzDiagnostics({ host: rootRef.value })
})

watch(
  () => props.modelValue,
  (value: number | null | undefined) => {
    text.value = value === null || value === undefined ? '' : String(value)
  },
  { immediate: true },
)

function parse(raw: string): number | null {
  if (raw.trim() === '') return null
  const parsed = Number(raw)
  return Number.isFinite(parsed) ? parsed : null
}

function normalize(value: number | null): number | null {
  if (value === null) return null
  let next = value
  if (typeof props.min === 'number' && next < props.min) next = props.min
  if (typeof props.max === 'number' && next > props.max) next = props.max
  if (typeof props.precision === 'number') {
    const factor = 10 ** props.precision
    next = Math.round(next * factor) / factor
  }
  return next
}

function commit(value: number | null): void {
  emit('update:modelValue', value)
}

function onInput(event: Event): void {
  const target = event.target as HTMLInputElement
  text.value = target.value
  if (props.readonly) return
  commit(normalize(parse(target.value)))
}

function onChange(): void {
  if (props.readonly) return
  const value = normalize(parse(text.value))
  text.value = value === null ? '' : String(value)
  commit(value)
  emit('change', value)
}

function stepBy(direction: 1 | -1): void {
  if (effectiveDisabled.value || props.readonly) return
  const base = normalize(parse(text.value)) ?? props.min ?? 0
  const next = normalize(base + direction * props.step)
  text.value = next === null ? '' : String(next)
  commit(next)
  emit('change', next)
}
</script>

<template>
  <div
    ref="rootRef"
    class="bz-input-number"
    :class="{
      'bz-input-number--disabled': effectiveDisabled,
      'bz-input-number--readonly': readonly,
      'bz-input-number--invalid': effectiveInvalid,
    }"
  >
    <input
      :id="inputId"
      class="bz-input-number__field"
      type="number"
      inputmode="decimal"
      :name="name"
      :value="text"
      :min="min"
      :max="max"
      :step="step"
      :placeholder="placeholder"
      :disabled="effectiveDisabled"
      :readonly="readonly"
      :aria-label="ariaLabel"
      :aria-invalid="effectiveInvalid ? 'true' : undefined"
      :aria-describedby="describedBy"
      @input="onInput"
      @change="onChange"
      @focus="emit('focus', $event)"
      @blur="emit('blur', $event)"
    />
    <template v-if="controls">
      <button
        type="button"
        class="bz-input-number__step"
        aria-label="减少"
        :disabled="effectiveDisabled || readonly"
        @click="stepBy(-1)"
      >
        −
      </button>
      <button
        type="button"
        class="bz-input-number__step"
        aria-label="增加"
        :disabled="effectiveDisabled || readonly"
        @click="stepBy(1)"
      >
        +
      </button>
    </template>
  </div>
</template>

<style>
.bz-input-number {
  display: inline-flex;
  align-items: stretch;
  overflow: hidden;
  box-sizing: border-box;
  height: var(--bz-comp-control-height);
  background: var(--bz-comp-input-bg);
  border: var(--bz-border-width) solid var(--bz-comp-input-border);
  border-radius: var(--bz-comp-control-radius);
  font-family: var(--bz-font-family-sans);
  font-size: var(--bz-comp-control-font-size);
  line-height: var(--bz-line-height-tight);
  color: var(--bz-comp-input-text);
  transition: border-color var(--bz-duration-fast) ease;
}

.bz-input-number:focus-within {
  border-color: var(--bz-comp-focus-border-color);
  box-shadow: 0 0 0 var(--bz-comp-focus-ring-width) var(--bz-comp-focus-ring-color);
}

.bz-input-number__field {
  flex: 1 1 auto;
  min-width: 0;
  height: 100%;
  padding: 0 var(--bz-comp-control-padding-x);
  border: 0;
  background: transparent;
  color: inherit;
  font: inherit;
  font-variant-numeric: tabular-nums;
  text-align: left;
}

.bz-input-number__field:focus {
  outline: none;
}

.bz-input-number__field::placeholder {
  color: var(--bz-comp-input-placeholder);
}

.bz-input-number__step {
  flex: none;
  width: var(--bz-comp-control-height);
  padding: 0;
  border: 0;
  border-left: var(--bz-border-width) solid var(--bz-comp-input-border);
  background: transparent;
  color: inherit;
  font: inherit;
  cursor: pointer;
}

.bz-input-number__step:disabled {
  cursor: var(--bz-comp-disable-cursor);
}

.bz-input-number__step:hover:not(:disabled) {
  background: var(--bz-color-surface-hover);
}

.bz-input-number--disabled {
  opacity: var(--bz-comp-disabled-opacity);
  cursor: var(--bz-comp-disable-cursor);
}

.bz-input-number--readonly {
  background: var(--bz-comp-readonly-bg);
  color: var(--bz-comp-readonly-text);
}

.bz-input-number--invalid {
  border-color: var(--bz-comp-input-error-border);
  background: var(--bz-comp-input-error-bg);
}
</style>
