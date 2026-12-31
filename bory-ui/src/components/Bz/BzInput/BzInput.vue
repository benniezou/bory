<!--
  BzInput · BZ 基础组件（权威 API：EP-10-02B-00 §4）
  · 仅封装原生 <input> 的视觉与交互，不做 trim / 格式化 / 掩码 / 业务校验
  · IME 组合期间不 emit；compositionend 按值去重补发一次
  · clear 严格按 update:modelValue → change → clear 顺序 emit
  · inheritAttrs=false：class/style 合并到根，其余 attrs 转发到原生 input
-->
<script setup lang="ts">
import { computed, nextTick, onMounted, ref, useAttrs, watch } from 'vue'
import { reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import { useBzFormItemContext } from '../_internal/formContext.ts'
import type { BzInputProps, BzInputEmits } from './BzInput.types.ts'

defineOptions({ name: 'BzInput', inheritAttrs: false })

const props = withDefaults(defineProps<BzInputProps>(), {
  modelValue: '',
  type: 'text',
  placeholder: undefined,
  name: undefined,
  id: undefined,
  autocomplete: undefined,
  maxlength: undefined,
  disabled: false,
  readonly: false,
  clearable: false,
  invalid: false,
})

const emit = defineEmits<BzInputEmits>()

const attrs = useAttrs()
const inputRef = ref<HTMLInputElement | null>(null)
const clearBtnRef = ref<HTMLButtonElement | null>(null)
const rootRef = ref<HTMLElement | null>(null)
const formItem = useBzFormItemContext()

function toDisplay(value: string | number | null | undefined): string {
  return value === null || value === undefined ? '' : String(value)
}

const innerValue = ref(toDisplay(props.modelValue))
const lastEmitted = ref(toDisplay(props.modelValue))
let composing = false

watch(
  () => props.modelValue,
  (value) => {
    if (composing) return
    const next = toDisplay(value)
    innerValue.value = next
    lastEmitted.value = next
  },
)

const effectiveDisabled = computed(() => props.disabled || formItem?.disabled.value || false)
const effectiveInvalid = computed(() => props.invalid || formItem?.invalid.value || false)
const effectiveId = computed(() => props.id ?? formItem?.inputId)
const showClear = computed(
  () => props.clearable && !effectiveDisabled.value && !props.readonly && innerValue.value.length > 0,
)

const wrapperClasses = computed(() => [
  {
    'bz-input--disabled': effectiveDisabled.value,
    'bz-input--readonly': props.readonly,
    'bz-input--invalid': effectiveInvalid.value,
  },
])

const inputAttrs = computed<Record<string, unknown>>(() => {
  const out: Record<string, unknown> = {}
  const explicitKeys = new Set([
    'class',
    'style',
    'id',
    'name',
    'placeholder',
    'autocomplete',
    'maxlength',
    'disabled',
    'readonly',
    'type',
    'aria-invalid',
  ])
  for (const [key, value] of Object.entries(attrs)) {
    if (explicitKeys.has(key) || key === 'aria-describedby') continue
    out[key] = value
  }
  const describedBy = [formItem?.describedBy.value, attrs['aria-describedby']]
    .filter((id): id is string => typeof id === 'string' && id.length > 0)
    .join(' ')
  if (describedBy) out['aria-describedby'] = describedBy
  return out
})

function isImeEvent(event: KeyboardEvent): boolean {
  return (
    composing ||
    event.isComposing ||
    (event as KeyboardEvent & { keyCode?: number }).keyCode === 229
  )
}

function handleCompositionStart(): void {
  composing = true
}

function handleCompositionEnd(event: CompositionEvent): void {
  composing = false
  const target = event.target as HTMLInputElement
  const value = target.value
  innerValue.value = value
  if (value !== lastEmitted.value) {
    lastEmitted.value = value
    emit('update:modelValue', value)
    formItem?.onChange()
  }
}

function handleInput(event: Event): void {
  const value = (event.target as HTMLInputElement).value
  innerValue.value = value
  if (composing) return
  if (value !== lastEmitted.value) {
    lastEmitted.value = value
    emit('update:modelValue', value)
  }
  formItem?.onChange()
}

function handleChange(event: Event): void {
  const value = (event.target as HTMLInputElement).value
  emit('change', value)
  formItem?.onChange()
}

function handleKeydown(event: KeyboardEvent): void {
  if (event.key !== 'Enter') return
  if (isImeEvent(event)) return
  emit('enter', event)
}

function handleClear(): void {
  if (!showClear.value) return
  const wasClearFocused = document.activeElement === clearBtnRef.value
  innerValue.value = ''
  lastEmitted.value = ''
  emit('update:modelValue', '')
  emit('change', '')
  emit('clear')
  formItem?.onChange()
  nextTick(() => {
    if (wasClearFocused || document.activeElement === document.body) {
      inputRef.value?.focus()
    }
  })
}

function handleFocus(event: FocusEvent): void {
  emit('focus', event)
}

function handleBlur(event: FocusEvent): void {
  formItem?.onBlur()
  emit('blur', event)
}

function focus(options?: FocusOptions): void {
  inputRef.value?.focus(options)
}

function blur(): void {
  inputRef.value?.blur()
}

onMounted(() => {
  reportBzDiagnostics({ host: rootRef.value })
})

defineExpose({ focus, blur })
</script>

<template>
  <div
    ref="rootRef"
    class="bz-input"
    :class="[wrapperClasses, attrs.class]"
    :style="attrs.style"
  >
    <span v-if="$slots.prefix" class="bz-input__prefix"><slot name="prefix" /></span>
    <input
      ref="inputRef"
      class="bz-input__field"
      :id="effectiveId"
      :type="type"
      :value="innerValue"
      :placeholder="placeholder"
      :disabled="effectiveDisabled"
      :readonly="readonly"
      :name="name"
      :autocomplete="autocomplete"
      :maxlength="maxlength"
      :aria-invalid="effectiveInvalid ? 'true' : undefined"
      v-bind="inputAttrs"
      @compositionstart="handleCompositionStart"
      @compositionend="handleCompositionEnd"
      @input="handleInput"
      @change="handleChange"
      @keydown="handleKeydown"
      @focus="handleFocus"
      @blur="handleBlur"
    />
    <button
      v-if="showClear"
      ref="clearBtnRef"
      type="button"
      class="bz-input__clear"
      aria-label="清空输入"
      @mousedown.prevent
      @click="handleClear"
    >
      <svg viewBox="0 0 16 16" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" aria-hidden="true">
        <path d="M4 4l8 8M12 4l-8 8" />
      </svg>
    </button>
    <span v-if="$slots.suffix" class="bz-input__suffix"><slot name="suffix" /></span>
  </div>
</template>

<style scoped>
.bz-input {
  display: inline-flex;
  align-items: center;
  gap: var(--bz-comp-control-gap);
  width: 100%;
  height: var(--bz-comp-control-height);
  padding: 0 var(--bz-comp-control-padding-x);
  background: var(--bz-comp-input-bg);
  border: var(--bz-border-width) solid var(--bz-comp-input-border);
  border-radius: var(--bz-comp-control-radius);
  color: var(--bz-comp-input-text);
  font-family: var(--bz-font-family-sans);
  font-size: var(--bz-comp-control-font-size);
  line-height: var(--bz-line-height-tight);
  box-sizing: border-box;
  transition:
    border-color var(--bz-duration-fast) ease,
    box-shadow var(--bz-duration-fast) ease;
}

.bz-input:focus-within {
  border-color: var(--bz-comp-focus-border-color);
  box-shadow: 0 0 0 var(--bz-comp-focus-ring-width) var(--bz-comp-focus-ring-color);
}

.bz-input--invalid {
  border-color: var(--bz-comp-input-error-border);
  background: var(--bz-comp-input-error-bg);
}

.bz-input--disabled {
  opacity: var(--bz-comp-disabled-opacity);
  cursor: var(--bz-comp-disable-cursor);
}

.bz-input--readonly {
  background: var(--bz-comp-readonly-bg);
}

.bz-input--readonly .bz-input__field {
  color: var(--bz-comp-readonly-text);
}

.bz-input__field {
  flex: 1 1 auto;
  min-width: 0;
  height: 100%;
  padding: 0;
  border: 0;
  background: transparent;
  color: var(--bz-comp-input-text);
  font-family: inherit;
  font-size: inherit;
  line-height: inherit;
  font-variant-numeric: tabular-nums;
  outline: none;
}

.bz-input__field:focus-visible {
  outline: none;
}

.bz-input__field::placeholder {
  color: var(--bz-comp-input-placeholder);
}

.bz-input__field:disabled {
  cursor: var(--bz-comp-disable-cursor);
}

.bz-input__prefix,
.bz-input__suffix {
  display: inline-flex;
  align-items: center;
  flex: 0 0 auto;
  gap: var(--bz-comp-control-gap);
  color: var(--bz-comp-input-placeholder);
}

.bz-input__clear {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex: 0 0 auto;
  width: var(--bz-comp-icon-size);
  height: var(--bz-comp-icon-size);
  padding: 0;
  border: 0;
  border-radius: var(--bz-radius-pill);
  background: transparent;
  color: var(--bz-comp-input-placeholder);
  line-height: 1;
  cursor: pointer;
}

.bz-input__clear svg {
  width: 100%;
  height: 100%;
}

.bz-input__clear:hover {
  background: var(--bz-color-surface-hover);
  color: var(--bz-comp-input-text);
}

.bz-input__clear:focus-visible {
  outline: var(--bz-comp-focus-ring-width) solid var(--bz-comp-focus-border-color);
  outline-offset: var(--bz-comp-focus-ring-offset);
}
</style>
