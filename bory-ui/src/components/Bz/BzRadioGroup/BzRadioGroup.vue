<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import {
  provideBzRadioGroupContext,
  type BzRadioRegistration,
} from '../_internal/choiceContext.ts'
import { useBzFormItemContext } from '../_internal/formContext.ts'
import { nextBzId } from '../_internal/id.ts'
import type { BzRadioGroupProps, BzRadioOption, BzRadioGroupEmits } from './BzRadioGroup.types.ts'

defineOptions({ name: 'BzRadioGroup' })

const props = withDefaults(defineProps<BzRadioGroupProps>(), {
  modelValue: undefined,
  disabled: false,
  invalid: false,
  name: undefined,
  options: undefined,
  buttonMode: false,
})

const emit = defineEmits<BzRadioGroupEmits>()

const rootRef = ref<HTMLElement | null>(null)
const formItem = useBzFormItemContext()
const fallbackName = nextBzId('bz-radio-group')
const registrations = new Set<BzRadioRegistration>()

const disabled = computed(() => props.disabled || formItem?.disabled.value || false)
const invalid = computed(() => props.invalid || formItem?.invalid.value || false)
const modelValue = computed(() => props.modelValue)
const name = computed(() => props.name ?? formItem?.inputId ?? fallbackName)

function select(value: string | number | boolean): void {
  if (disabled.value) return
  emit('update:modelValue', value)
  emit('change', value)
  formItem?.onChange()
}

function register(item: BzRadioRegistration): () => void {
  registrations.add(item)
  return () => {
    registrations.delete(item)
  }
}

const optionList = computed<readonly BzRadioOption[]>(() => props.options ?? [])
const enabledOptions = computed(() => optionList.value.filter((item: BzRadioOption) => !item.disabled))

/** options 模式下的 roving tabindex：选中项（否则首个可用项）为 0，其余 -1 */
function optionTabIndex(value: string | number | boolean): number {
  const list = optionList.value
  if (list.length === 0) return -1
  const checkedOption = list.find((item: BzRadioOption) => item.value === modelValue.value && !item.disabled)
  const target = checkedOption ?? enabledOptions.value[0]
  return target && target.value === value ? 0 : -1
}

function focusOption(index: number): void {
  const host = rootRef.value
  if (!host) return
  const next = (host as unknown as HTMLElement).querySelector(`[data-bz-radio-index="${index}"]`) as HTMLElement | null
  next?.focus()
}

/** options 模式的箭头导航：在可用项之间移动并即时选中（WAI-ARIA radiogroup 惯例） */
function handleOptionKey(event: KeyboardEvent, index: number): void {
  const keys = ['ArrowRight', 'ArrowDown', 'ArrowLeft', 'ArrowUp', 'Home', 'End']
  if (!keys.includes(event.key)) return
  const enabled = enabledOptions.value
  if (enabled.length === 0) return
  event.preventDefault()
  const current = optionList.value[index]
  let nextOption: BzRadioOption | undefined
  if (event.key === 'Home') nextOption = enabled[0]
  else if (event.key === 'End') nextOption = enabled[enabled.length - 1]
  else {
    const base = current && !current.disabled ? enabled.indexOf(current) : -1
    const delta = event.key === 'ArrowRight' || event.key === 'ArrowDown' ? 1 : -1
    const from = base === -1 ? (delta === 1 ? -1 : 0) : base
    nextOption = enabled[(from + delta + enabled.length) % enabled.length]
  }
  if (!nextOption) return
  select(nextOption.value)
  const nextIndex = optionList.value.indexOf(nextOption)
  if (nextIndex >= 0) focusOption(nextIndex)
}

function handleArrow(event: KeyboardEvent, current: BzRadioRegistration): void {
  const keys = ['ArrowRight', 'ArrowDown', 'ArrowLeft', 'ArrowUp', 'Home', 'End']
  if (!keys.includes(event.key)) return
  const enabled = [...registrations].filter((item) => !item.isDisabled())
  if (enabled.length === 0) return
  if (!enabled.includes(current)) return
  event.preventDefault()
  let next: BzRadioRegistration | undefined
  if (event.key === 'Home') next = enabled[0]
  else if (event.key === 'End') next = enabled[enabled.length - 1]
  else {
    const currentIndex = enabled.indexOf(current)
    const delta = event.key === 'ArrowRight' || event.key === 'ArrowDown' ? 1 : -1
    next = enabled[(currentIndex + delta + enabled.length) % enabled.length]
  }
  if (next && next !== current) {
    next.select()
    next.focus()
  }
}

provideBzRadioGroupContext({
  modelValue,
  disabled,
  invalid,
  name,
  select,
  register,
  handleArrow,
})

onMounted(() => {
  reportBzDiagnostics({ host: rootRef.value })
})
</script>

<template>
  <div
    ref="rootRef"
    class="bz-radio-group"
    role="radiogroup"
    :aria-invalid="invalid ? 'true' : undefined"
    :aria-disabled="disabled ? 'true' : undefined"
    :aria-describedby="formItem?.describedBy.value"
    :aria-labelledby="formItem?.hasLabel.value ? formItem.labelId : undefined"
  >
    <template v-if="optionList.length > 0">
      <button
        v-for="(option, index) in optionList"
        :key="String(option.value)"
        type="button"
        role="radio"
        class="bz-radio-group__button"
        :class="{
          'bz-radio-group__button--active': modelValue === option.value,
        }"
        :data-bz-radio-index="index"
        :aria-checked="modelValue === option.value ? 'true' : 'false'"
        :tabindex="optionTabIndex(option.value)"
        :disabled="disabled || option.disabled"
        @click="select(option.value)"
        @keydown="handleOptionKey($event, index)"
      >
        {{ option.label }}
      </button>
    </template>
    <slot v-else />
  </div>
</template>

<style scoped>
.bz-radio-group {
  display: inline-flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--bz-comp-form-item-gap);
  font-family: var(--bz-font-family-sans);
  font-size: var(--bz-comp-control-font-size);
  color: var(--bz-comp-input-text);
}

/* 按钮形态（T-19）：与 BzButton 共用控件高度与内距权威令牌 */
.bz-radio-group__button {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  box-sizing: border-box;
  height: var(--bz-comp-control-height);
  padding: 0 var(--bz-comp-control-padding-x);
  border: var(--bz-border-width) solid var(--bz-comp-input-border);
  border-radius: var(--bz-comp-control-radius);
  background: var(--bz-comp-input-bg);
  color: var(--bz-comp-input-text);
  font: inherit;
  white-space: nowrap;
  cursor: pointer;
  transition:
    background-color var(--bz-duration-fast) ease,
    border-color var(--bz-duration-fast) ease,
    color var(--bz-duration-fast) ease;
}

.bz-radio-group__button:focus-visible {
  outline: var(--bz-comp-focus-ring-width) solid var(--bz-comp-focus-border-color);
  outline-offset: var(--bz-comp-focus-ring-offset);
}

.bz-radio-group__button--active {
  border-color: var(--bz-color-action-primary);
  background: var(--bz-color-action-primary);
  color: var(--bz-color-action-primary-text);
}

.bz-radio-group__button:disabled {
  opacity: var(--bz-comp-disabled-opacity);
  cursor: var(--bz-comp-disable-cursor);
}
</style>
