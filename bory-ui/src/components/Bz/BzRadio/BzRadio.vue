<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import { useBzRadioGroupContext } from '../_internal/choiceContext.ts'
import { useBzFormItemContext } from '../_internal/formContext.ts'
import { nextBzId } from '../_internal/id.ts'
import type { BzRadioProps, BzRadioEmits } from './BzRadio.types.ts'

defineOptions({ name: 'BzRadio', inheritAttrs: false })

const props = defineProps<BzRadioProps>()

const emit = defineEmits<BzRadioEmits>()

const rootRef = ref<HTMLElement | null>(null)
const inputRef = ref<HTMLInputElement | null>(null)
const group = useBzRadioGroupContext()
const formItem = useBzFormItemContext()
const fallbackName = nextBzId('bz-radio')
let unregister: (() => void) | null = null

const checked = computed(() => {
  if (group) return group.modelValue.value === props.value
  return props.modelValue === props.value
})
const effectiveDisabled = computed(
  () => props.disabled || group?.disabled.value || formItem?.disabled.value || false,
)
const effectiveInvalid = computed(
  () => props.invalid || group?.invalid.value || formItem?.invalid.value || false,
)
const effectiveName = computed(() => group?.name.value ?? props.name ?? fallbackName)
const describedBy = computed(() => formItem?.describedBy.value)

function syncNativeState(): void {
  if (inputRef.value) inputRef.value.checked = checked.value
}

function handleSelect(): void {
  if (effectiveDisabled.value) {
    syncNativeState()
    return
  }
  if (group) {
    group.select(props.value)
  } else {
    emit('update:modelValue', props.value)
    emit('change', props.value)
    formItem?.onChange()
  }
  void nextTick(syncNativeState)
}

function handleBlur(): void {
  formItem?.onBlur()
}

function handleChange(event: Event): void {
  if (effectiveDisabled.value) {
    syncNativeState()
    return
  }
  if ((event.target as HTMLInputElement).checked) handleSelect()
}

function handleKeydown(event: KeyboardEvent): void {
  if (!group) return
  group.handleArrow(event, registration)
}

const registration = {
  value: props.value,
  isDisabled: () => effectiveDisabled.value,
  focus: () => inputRef.value?.focus(),
  select: () => {
    if (effectiveDisabled.value) return
    if (inputRef.value) inputRef.value.checked = true
    handleSelect()
  },
}

watch(() => [props.value, checked.value, props.modelValue, effectiveDisabled.value], syncNativeState)

onMounted(() => {
  syncNativeState()
  if (group) unregister = group.register(registration)
  reportBzDiagnostics({ host: rootRef.value })
})

onBeforeUnmount(() => {
  unregister?.()
})

defineExpose({ focus: () => inputRef.value?.focus(), input: inputRef })
</script>

<template>
  <label
    ref="rootRef"
    class="bz-radio"
    :class="{
      'bz-radio--checked': checked,
      'bz-radio--disabled': effectiveDisabled,
      'bz-radio--invalid': effectiveInvalid,
    }"
    v-bind="$attrs"
  >
    <input
      ref="inputRef"
      class="bz-radio__input"
      type="radio"
      :checked="checked"
      :value="String(value)"
      :id="group ? undefined : formItem?.inputId"
      :name="effectiveName"
      :disabled="effectiveDisabled"
      :aria-invalid="effectiveInvalid ? 'true' : undefined"
      :aria-describedby="describedBy"
      @change="handleChange"
      @blur="handleBlur"
      @keydown="handleKeydown"
    />
    <span class="bz-radio__dot" aria-hidden="true" />
    <span v-if="$slots.default" class="bz-radio__label"><slot /></span>
  </label>
</template>

<style scoped>
.bz-radio {
  position: relative;
  display: inline-flex;
  align-items: center;
  gap: var(--bz-comp-control-gap);
  min-height: var(--bz-comp-control-height);
  font-family: var(--bz-font-family-sans);
  font-size: var(--bz-comp-control-font-size);
  color: var(--bz-comp-input-text);
  cursor: pointer;
}

.bz-radio__input {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  margin: 0;
  opacity: 0;
  cursor: inherit;
}

.bz-radio__dot {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex: 0 0 auto;
  width: var(--bz-comp-radio-size);
  height: var(--bz-comp-radio-size);
  border: var(--bz-border-width) solid var(--bz-comp-input-border);
  border-radius: var(--bz-radius-pill);
  background: var(--bz-comp-input-bg);
  transition: border-color var(--bz-duration-fast) ease, box-shadow var(--bz-duration-fast) ease;
}

.bz-radio__dot::after {
  content: '';
  width: 45%;
  height: 45%;
  border-radius: var(--bz-radius-pill);
  background: var(--bz-color-action-primary);
  opacity: 0;
}

.bz-radio--checked .bz-radio__dot {
  border-color: var(--bz-color-action-primary);
}

.bz-radio--checked .bz-radio__dot::after {
  opacity: 1;
}

.bz-radio__input:focus-visible + .bz-radio__dot {
  border-color: var(--bz-comp-focus-border-color);
  box-shadow: 0 0 0 var(--bz-comp-focus-ring-width) var(--bz-comp-focus-ring-color);
}

.bz-radio--invalid .bz-radio__dot {
  border-color: var(--bz-comp-input-error-border);
  background: var(--bz-comp-input-error-bg);
}

.bz-radio--disabled {
  opacity: var(--bz-comp-disabled-opacity);
  cursor: var(--bz-comp-disable-cursor);
}

.bz-radio__label {
  line-height: var(--bz-line-height-tight);
}
</style>
