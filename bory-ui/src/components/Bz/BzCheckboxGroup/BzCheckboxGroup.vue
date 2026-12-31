<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import { provideBzCheckboxGroupContext } from '../_internal/choiceContext.ts'
import { useBzFormItemContext } from '../_internal/formContext.ts'
import type { BzCheckboxGroupProps, BzCheckboxGroupEmits } from './BzCheckboxGroup.types.ts'

defineOptions({ name: 'BzCheckboxGroup' })

const props = withDefaults(defineProps<BzCheckboxGroupProps>(), {
  modelValue: () => [],
  disabled: false,
  invalid: false,
  name: undefined,
})

const emit = defineEmits<BzCheckboxGroupEmits>()

const rootRef = ref<HTMLElement | null>(null)
const formItem = useBzFormItemContext()

const disabled = computed(() => props.disabled || formItem?.disabled.value || false)
const invalid = computed(() => props.invalid || formItem?.invalid.value || false)
const modelValue = computed(() => props.modelValue ?? [])
const name = computed(() => props.name)

function toggle(value: string | number | boolean, checked: boolean): void {
  if (disabled.value) return
  const next = checked
    ? modelValue.value.some((item) => item === value)
      ? [...modelValue.value]
      : [...modelValue.value, value]
    : modelValue.value.filter((item) => item !== value)
  emit('update:modelValue', next)
  emit('change', next)
  formItem?.onChange()
}

provideBzCheckboxGroupContext({
  modelValue,
  disabled,
  invalid,
  name,
  toggle,
})

onMounted(() => {
  reportBzDiagnostics({ host: rootRef.value })
})
</script>

<template>
  <div
    ref="rootRef"
    class="bz-checkbox-group"
    role="group"
    :aria-invalid="invalid ? 'true' : undefined"
    :aria-disabled="disabled ? 'true' : undefined"
    :aria-describedby="formItem?.describedBy.value"
    :aria-labelledby="formItem?.hasLabel.value ? formItem.labelId : undefined"
  >
    <slot />
  </div>
</template>

<style scoped>
.bz-checkbox-group {
  display: inline-flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--bz-comp-form-item-gap);
  font-family: var(--bz-font-family-sans);
  font-size: var(--bz-comp-control-font-size);
  color: var(--bz-comp-input-text);
}
</style>
