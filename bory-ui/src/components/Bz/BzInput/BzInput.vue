<!--
  BzInput · BZ 基础组件（真实现）
  尺寸：高度走 --bz-comp-control-height（三档密度 / 未初始化诊断兜底）
  焦点：wrapper :focus-within 统一画焦点环；错误态由 invalid 控制 aria-invalid
-->
<script setup lang="ts">
import { computed, nextTick, onMounted, ref, useAttrs } from 'vue'
import { reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import type { BzInputProps } from './BzInput.types.ts'

defineOptions({ name: 'BzInput', inheritAttrs: false })

const props = withDefaults(defineProps<BzInputProps>(), {
  modelValue: '',
  size: 'default',
  placeholder: '',
  disabled: false,
  readonly: false,
  clearable: false,
  invalid: false,
  type: 'text',
  name: undefined,
  autocomplete: 'off',
})

const emit = defineEmits<{
  (e: 'update:modelValue', value: string): void
  (e: 'input', value: string, event: Event): void
  (e: 'clear'): void
  (e: 'focus', event: FocusEvent): void
  (e: 'blur', event: FocusEvent): void
}>()

const attrs = useAttrs()
const inputRef = ref<HTMLInputElement | null>(null)
/** 外壳元素引用：用于按「就近密度作用域」做诊断 */
const rootRef = ref<HTMLElement | null>(null)

const displayValue = computed(() => (props.modelValue === null || props.modelValue === undefined ? '' : String(props.modelValue)))
const showClear = computed(() => props.clearable && !props.disabled && !props.readonly && displayValue.value.length > 0)
const isInteractive = computed(() => !props.disabled && !props.readonly)

const wrapperClasses = computed(() => [
  'bz-input',
  `bz-input--${props.size}`,
  {
    'bz-input--disabled': props.disabled,
    'bz-input--readonly': props.readonly,
    'bz-input--invalid': props.invalid,
    'bz-input--has-prefix': !!useAttrs().prefix,
  },
])

function handleInput(event: Event): void {
  const value = (event.target as HTMLInputElement).value
  emit('update:modelValue', value)
  emit('input', value, event)
}

/**
 * 清空按钮：mousedown 必须 preventDefault。
 * 原因：按钮虽 tabindex=-1 不参与 Tab 序列，但鼠标按下仍会把焦点移走 → input 先 blur
 * （宿主通常在 blur 里跑校验/提交），随后 click 才把值清空，出现「校验看到旧值」的错序。
 * 阻止默认焦点转移后，input 全程不失焦，blur 校验不会被无关操作打断。
 */
function handleClear(): void {
  if (!showClear.value) return
  emit('update:modelValue', '')
  emit('clear')
  nextTick(() => inputRef.value?.focus())
}

function handleFocus(event: FocusEvent): void {
  emit('focus', event)
}

function handleBlur(event: FocusEvent): void {
  emit('blur', event)
}

function focus(): void {
  inputRef.value?.focus()
}

function blur(): void {
  inputRef.value?.blur()
}

onMounted(() => {
  // 传 host：局部密度容器内的输入框不应被误报为「密度未初始化」
  reportBzDiagnostics({ host: rootRef.value })
})

defineExpose({ focus, blur, isInteractive })
</script>

<template>
  <div ref="rootRef" class="bz-input-shell" :class="wrapperClasses">
    <span v-if="$slots.prefix" class="bz-input__prefix"><slot name="prefix" /></span>
    <input
      ref="inputRef"
      class="bz-input__inner"
      :type="type"
      :value="displayValue"
      :placeholder="placeholder"
      :disabled="disabled"
      :readonly="readonly"
      :name="name"
      :autocomplete="autocomplete"
      :aria-invalid="invalid ? 'true' : undefined"
      v-bind="attrs"
      @input="handleInput"
      @focus="handleFocus"
      @blur="handleBlur"
    />
    <button
      v-if="showClear"
      type="button"
      class="bz-input__clear"
      aria-label="清空"
      tabindex="-1"
      @mousedown.prevent
      @click="handleClear"
    >
      ×
    </button>
    <span v-if="$slots.suffix" class="bz-input__suffix"><slot name="suffix" /></span>
  </div>
</template>

<style scoped>
.bz-input-shell {
  display: inline-flex;
  align-items: center;
  gap: var(--bz-comp-control-gap);
  width: 100%;
  height: var(--bz-comp-control-height);
  padding: 0 var(--bz-comp-input-padding-x);
  background: var(--bz-comp-input-bg);
  border: var(--bz-border-width) solid var(--bz-comp-input-border);
  border-radius: var(--bz-comp-control-radius);
  transition: border-color var(--bz-duration-fast) ease, box-shadow var(--bz-duration-fast) ease;
}

.bz-input-shell:focus-within {
  border-color: var(--bz-comp-focus-border-color);
  box-shadow: 0 0 0 var(--bz-comp-focus-ring-width) var(--bz-comp-focus-ring-color);
}

.bz-input--small {
  height: var(--bz-comp-control-height-sm);
  font-size: var(--bz-font-size-sm);
}

.bz-input--large {
  height: var(--bz-comp-control-height-lg);
  font-size: var(--bz-font-size-lg);
}

.bz-input--disabled {
  opacity: var(--bz-comp-disabled-opacity);
  cursor: var(--bz-comp-disable-cursor);
}

.bz-input--readonly {
  background: var(--bz-color-surface-subtle);
}

.bz-input--invalid {
  border-color: var(--bz-comp-input-error-border);
  background: var(--bz-comp-input-error-bg);
}

.bz-input__inner {
  /* ERP 物料编码 / 单号 / 金额：等宽数字保证纵向对齐 */
  font-variant-numeric: tabular-nums;
  flex: 1 1 auto;
  min-width: 0;
  height: 100%;
  padding: 0;
  border: 0;
  outline: 0;
  background: transparent;
  color: var(--bz-comp-input-text);
  font-family: var(--bz-font-family-sans);
  font-size: inherit;
}

.bz-input__inner::placeholder {
  color: var(--bz-comp-input-placeholder);
}

.bz-input__inner:disabled {
  cursor: var(--bz-comp-disable-cursor);
}

.bz-input__prefix,
.bz-input__suffix {
  display: inline-flex;
  align-items: center;
  flex: 0 0 auto;
  color: var(--bz-color-text-tertiary);
}

.bz-input__clear {
  flex: 0 0 auto;
  width: var(--bz-comp-icon-size);
  height: var(--bz-comp-icon-size);
  padding: 0;
  border: 0;
  border-radius: var(--bz-radius-pill);
  background: var(--bz-color-surface-subtle);
  color: var(--bz-color-text-tertiary);
  font-size: var(--bz-font-size-xs);
  line-height: 1;
  cursor: pointer;
}

.bz-input__clear:hover {
  color: var(--bz-color-text-primary);
}
</style>
