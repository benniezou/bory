<script setup lang="ts">
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import { reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import { useBzCheckboxGroupContext } from '../_internal/choiceContext.ts'
import { useBzFormItemContext } from '../_internal/formContext.ts'
import type { BzCheckboxProps, BzCheckboxEmits } from './BzCheckbox.types.ts'

defineOptions({ name: 'BzCheckbox', inheritAttrs: false })

const props = withDefaults(defineProps<BzCheckboxProps>(), {
  modelValue: false,
  value: undefined,
  indeterminate: false,
  disabled: false,
  invalid: false,
  name: undefined,
  ariaLabel: undefined,
})

const emit = defineEmits<BzCheckboxEmits>()

const rootRef = ref<HTMLElement | null>(null)
const inputRef = ref<HTMLInputElement | null>(null)
const group = useBzCheckboxGroupContext()
const formItem = useBzFormItemContext()

const checked = computed(() => {
  if (group) {
    return group.modelValue.value.some((item) => item === props.value)
  }
  return props.modelValue === true
})
const effectiveDisabled = computed(
  () => props.disabled || group?.disabled.value || formItem?.disabled.value || false,
)
const effectiveInvalid = computed(
  () => props.invalid || group?.invalid.value || formItem?.invalid.value || false,
)
const effectiveName = computed(() => group?.name.value ?? props.name)
const describedBy = computed(() => formItem?.describedBy.value)

function syncNativeState(): void {
  if (!inputRef.value) return
  inputRef.value.indeterminate = props.indeterminate
  inputRef.value.checked = checked.value
}

function handleBlur(): void {
  formItem?.onBlur()
}

function handleChange(event: Event): void {
  if (effectiveDisabled.value) {
    syncNativeState()
    return
  }
  const nextChecked = (event.target as HTMLInputElement).checked
  if (group) {
    group.toggle(props.value ?? true, nextChecked)
  } else {
    emit('update:modelValue', nextChecked)
    emit('change', nextChecked)
    formItem?.onChange()
  }
  void nextTick(syncNativeState)
}

watch(() => [checked.value, props.indeterminate], syncNativeState)
watch(
  () => [effectiveDisabled.value],
  () => syncNativeState(),
)

onMounted(() => {
  syncNativeState()
  reportBzDiagnostics({ host: rootRef.value })
})

defineExpose({ focus: () => inputRef.value?.focus(), input: inputRef })
</script>

<template>
  <label
    ref="rootRef"
    class="bz-checkbox"
    :class="{
      'bz-checkbox--checked': checked,
      'bz-checkbox--disabled': effectiveDisabled,
      'bz-checkbox--indeterminate': indeterminate,
      'bz-checkbox--invalid': effectiveInvalid,
    }"
    v-bind="$attrs"
  >
    <input
      ref="inputRef"
      class="bz-checkbox__input"
      type="checkbox"
      :checked="checked"
      :indeterminate="indeterminate"
      :disabled="effectiveDisabled"
      :id="group ? undefined : formItem?.inputId"
      :name="effectiveName"
      :value="value !== undefined ? String(value) : undefined"
      :aria-invalid="effectiveInvalid ? 'true' : undefined"
      :aria-describedby="describedBy"
      :aria-label="ariaLabel"
      :aria-checked="indeterminate ? 'mixed' : undefined"
      @change="handleChange"
      @blur="handleBlur"
    />
    <span class="bz-checkbox__box" aria-hidden="true" />
    <span v-if="$slots.default" class="bz-checkbox__label"><slot /></span>
  </label>
</template>

<style scoped>
.bz-checkbox {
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

.bz-checkbox__input {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  margin: 0;
  opacity: 0;
  cursor: inherit;
}

.bz-checkbox__box {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex: 0 0 auto;
  width: var(--bz-comp-checkbox-size);
  height: var(--bz-comp-checkbox-size);
  border: var(--bz-border-width) solid var(--bz-comp-input-border);
  border-radius: var(--bz-radius-control);
  background: var(--bz-comp-input-bg);
  transition: border-color var(--bz-duration-fast) ease, background var(--bz-duration-fast) ease,
    box-shadow var(--bz-duration-fast) ease;
}

.bz-checkbox__box::after {
  content: '';
  width: 45%;
  height: 25%;
  border-left: var(--bz-comp-spinner-ring-width) solid var(--bz-comp-button-danger-text);
  border-bottom: var(--bz-comp-spinner-ring-width) solid var(--bz-comp-button-danger-text);
  opacity: 0;
  transform: rotate(-45deg) translate(0, calc(var(--bz-border-width) * -1));
}

.bz-checkbox--checked .bz-checkbox__box {
  border-color: var(--bz-color-action-primary);
  background: var(--bz-color-action-primary);
}

.bz-checkbox--checked .bz-checkbox__box::after {
  opacity: 1;
}

.bz-checkbox--indeterminate .bz-checkbox__box {
  border-color: var(--bz-color-action-primary);
  background: var(--bz-color-action-soft);
}

.bz-checkbox--indeterminate .bz-checkbox__box::after {
  width: 55%;
  height: 0;
  border-bottom: var(--bz-comp-spinner-ring-width) solid var(--bz-color-action-primary);
  border-left: 0;
  opacity: 1;
  transform: none;
}

.bz-checkbox__input:focus-visible + .bz-checkbox__box {
  border-color: var(--bz-comp-focus-border-color);
  box-shadow: 0 0 0 var(--bz-comp-focus-ring-width) var(--bz-comp-focus-ring-color);
}

.bz-checkbox--invalid .bz-checkbox__box {
  border-color: var(--bz-comp-input-error-border);
  background: var(--bz-comp-input-error-bg);
}

.bz-checkbox--disabled {
  opacity: var(--bz-comp-disabled-opacity);
  cursor: var(--bz-comp-disable-cursor);
}

.bz-checkbox__label {
  line-height: var(--bz-line-height-tight);
}
</style>
