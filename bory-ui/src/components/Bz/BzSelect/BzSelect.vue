<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch, useAttrs } from 'vue'
import { reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import { captureBzAppearanceAttributes, type BzAppearanceAttributes } from '../_internal/context.ts'
import { useBzFloating } from '../_internal/floating.ts'
import { nextBzId } from '../_internal/id.ts'
import { useBzFormItemContext } from '../_internal/formContext.ts'
import type { BzSelectOption, BzSelectProps, BzSelectValue, BzSelectEmits } from './BzSelect.types.ts'

defineOptions({ name: 'BzSelect', inheritAttrs: false })

const props = withDefaults(defineProps<BzSelectProps>(), {
  modelValue: null,
  placeholder: '',
  disabled: false,
  readonly: false,
  clearable: false,
  loading: false,
  invalid: false,
  multiple: false,
  filterable: false,
  emptyText: '暂无选项',
  name: undefined,
  id: undefined,
  ariaLabel: undefined,
})

const emit = defineEmits<BzSelectEmits>()

const attrs = useAttrs()
const formItem = useBzFormItemContext()
const selectId = nextBzId('bz-select')
const controlId = computed(() => props.id ?? formItem?.inputId ?? selectId)
const listboxId = computed(() => `${controlId.value}-listbox`)

const rootRef = ref<HTMLElement | null>(null)
const triggerRef = ref<HTMLElement | null>(null)
const popperRef = ref<HTMLElement | null>(null)
const searchInputRef = ref<HTMLInputElement | null>(null)
const open = ref(false)
const query = ref('')
const activeIndex = ref(-1)
const appearanceAttrs = ref<BzAppearanceAttributes>({})

const effectiveDisabled = computed(() => props.disabled || formItem?.disabled.value || false)
const effectiveInvalid = computed(() => props.invalid || formItem?.invalid.value || false)
const describedBy = computed(() => formItem?.describedBy.value)

/**
 * 名称关联：`div[role=combobox]` 不是 labelable 元素，`<label for>` 不产生可访问名称；
 * 未显式传 ariaLabel 时必须指到表单行的 labelId，否则读屏只有「组合框」没有字段名。
 */
const labelledBy = computed(() =>
  props.ariaLabel || !formItem?.hasLabel.value ? undefined : formItem.labelId,
)

const selectedValues = computed<BzSelectValue[]>(() => {
  if (props.multiple) {
    return Array.isArray(props.modelValue) ? [...props.modelValue] : []
  }
  if (Array.isArray(props.modelValue)) {
    return props.modelValue.length > 0 ? [props.modelValue[0]] : []
  }
  return props.modelValue === null || props.modelValue === undefined ? [] : [props.modelValue]
})

const selectedOptions = computed(() =>
  selectedValues.value.map((value) => {
    const option = props.options.find((item) => item.value === value)
    return option ?? { label: String(value), value }
  }),
)
const visibleChips = computed(() => selectedOptions.value.slice(0, 2))
const hiddenChipCount = computed(() => Math.max(0, selectedOptions.value.length - 2))

const filteredOptions = computed(() => {
  const keyword = query.value.trim().toLowerCase()
  if (!props.filterable || !keyword) return props.options
  return props.options.filter((option) => {
    return (
      option.label.toLowerCase().includes(keyword) ||
      String(option.value).toLowerCase().includes(keyword)
    )
  })
})

const activeOption = computed<BzSelectOption | undefined>(() =>
  activeIndex.value >= 0 ? filteredOptions.value[activeIndex.value] : undefined,
)
const activeDescendant = computed(() =>
  activeOption.value ? optionId(activeOption.value, activeIndex.value) : undefined,
)

const hasValue = computed(() => selectedValues.value.length > 0)
const showClear = computed(
  () => props.clearable && hasValue.value && !effectiveDisabled.value && !props.readonly,
)
const hiddenValue = computed(() => selectedValues.value.map(String).join(','))

const { style: floatingStyle, update: updateFloating } = useBzFloating(triggerRef, popperRef, {
  placement: 'bottom',
  open,
})

function optionId(option: BzSelectOption, index: number): string {
  return `${listboxId.value}-option-${index}-${encodeURIComponent(String(option.value))}`
}

function isSelected(option: BzSelectOption): boolean {
  return selectedValues.value.some((value) => value === option.value)
}

function isOptionDisabled(option: BzSelectOption): boolean {
  return option.disabled === true || effectiveDisabled.value || props.loading
}

function focusTrigger(): void {
  triggerRef.value?.focus()
}

function firstEnabledIndex(): number {
  if (props.filterable && props.multiple) return -1
  const selectedIndex = filteredOptions.value.findIndex(
    (option) => !isOptionDisabled(option) && isSelected(option),
  )
  if (selectedIndex >= 0) return selectedIndex
  return filteredOptions.value.findIndex((option) => !isOptionDisabled(option))
}

function openDropdown(): void {
  if (effectiveDisabled.value || props.readonly || open.value) return
  open.value = true
  query.value = ''
  activeIndex.value = firstEnabledIndex()
  appearanceAttrs.value = captureBzAppearanceAttributes(triggerRef.value)
  emit('open')
  void nextTick(() => {
    updateFloating()
    if (props.filterable) searchInputRef.value?.focus()
  })
}

function closeDropdown(options: { focus?: boolean } = {}): void {
  if (!open.value) return
  open.value = false
  query.value = ''
  activeIndex.value = -1
  emit('close')
  if (options.focus) focusTrigger()
}

function moveActive(delta: number): void {
  const enabledIndexes = filteredOptions.value
    .map((option, index) => ({ option, index }))
    .filter(({ option }) => !isOptionDisabled(option))
    .map(({ index }) => index)
  if (enabledIndexes.length === 0) {
    activeIndex.value = -1
    return
  }
  const currentPos = enabledIndexes.indexOf(activeIndex.value)
  let nextPos: number
  if (currentPos === -1) {
    nextPos = delta > 0 ? 0 : enabledIndexes.length - 1
  } else {
    nextPos = (currentPos + delta + enabledIndexes.length) % enabledIndexes.length
  }
  activeIndex.value = enabledIndexes[nextPos]
}

function setEdgeActive(edge: 'first' | 'last'): void {
  const enabledIndexes = filteredOptions.value
    .map((option, index) => ({ option, index }))
    .filter(({ option }) => !isOptionDisabled(option))
    .map(({ index }) => index)
  activeIndex.value = edge === 'first' ? (enabledIndexes[0] ?? -1) : (enabledIndexes.at(-1) ?? -1)
}

function selectOption(option: BzSelectOption): void {
  if (isOptionDisabled(option)) return
  if (props.multiple) {
    const current = selectedValues.value
    const exists = current.some((value) => value === option.value)
    const next = exists ? current.filter((value) => value !== option.value) : [...current, option.value]
    emit('update:modelValue', next)
    emit('change', next)
    formItem?.onChange()
    query.value = ''
    activeIndex.value = -1
    void nextTick(() => {
      updateFloating()
      if (props.filterable) searchInputRef.value?.focus()
      else focusTrigger()
    })
    return
  }
  emit('update:modelValue', option.value)
  emit('change', option.value)
  formItem?.onChange()
  closeDropdown({ focus: true })
}

function handleClear(): void {
  if (effectiveDisabled.value || props.readonly) return
  const next = props.multiple ? [] : null
  emit('update:modelValue', next)
  emit('change', next)
  emit('clear')
  formItem?.onChange()
  focusTrigger()
}

function handleTriggerClick(): void {
  if (effectiveDisabled.value || props.readonly) return
  if (open.value) closeDropdown()
  else openDropdown()
}

function handleSearchInput(event: Event): void {
  query.value = (event.target as HTMLInputElement).value
  activeIndex.value = firstEnabledIndex()
  emit('search', query.value)
  void nextTick(updateFloating)
}

function handleKeydown(event: KeyboardEvent): void {
  if (effectiveDisabled.value) return
  const isSearchInput = event.target === searchInputRef.value
  switch (event.key) {
    case 'ArrowDown':
      event.preventDefault()
      if (!open.value) openDropdown()
      else moveActive(1)
      break
    case 'ArrowUp':
      event.preventDefault()
      if (!open.value) {
        openDropdown()
        setEdgeActive('last')
      } else moveActive(-1)
      break
    case 'Home':
      if (isSearchInput) return
      if (open.value) {
        event.preventDefault()
        setEdgeActive('first')
      }
      break
    case 'End':
      if (isSearchInput) return
      if (open.value) {
        event.preventDefault()
        setEdgeActive('last')
      }
      break
    case 'Enter':
      event.preventDefault()
      if (!open.value) {
        openDropdown()
      } else if (activeOption.value) {
        selectOption(activeOption.value)
      }
      break
    case ' ':
      if (isSearchInput) return
      event.preventDefault()
      if (!open.value) {
        openDropdown()
      } else if (activeOption.value) {
        selectOption(activeOption.value)
      }
      break
    case 'Escape':
      if (open.value) {
        event.preventDefault()
        closeDropdown({ focus: true })
      }
      break
    case 'Tab':
      if (open.value) closeDropdown()
      break
  }
}

function handleFocusIn(event: FocusEvent): void {
  emit('focus', event)
}

function handleFocusOut(event: FocusEvent): void {
  const nextTarget = event.relatedTarget as Node | null
  if (!nextTarget) {
    if (open.value) closeDropdown()
    formItem?.onBlur()
    emit('blur', event)
    return
  }
  if (rootRef.value?.contains(nextTarget)) return
  if (popperRef.value?.contains(nextTarget)) return
  if (open.value) closeDropdown()
  formItem?.onBlur()
  emit('blur', event)
}

function handleDocumentPointerDown(event: Event): void {
  const target = event.target as Node | null
  if (!target) return
  if (rootRef.value?.contains(target) || popperRef.value?.contains(target)) return
  closeDropdown()
}

watch(open, (isOpen) => {
  if (typeof document === 'undefined') return
  if (isOpen) document.addEventListener('mousedown', handleDocumentPointerDown)
  else document.removeEventListener('mousedown', handleDocumentPointerDown)
})

watch(filteredOptions, () => {
  if (activeIndex.value >= filteredOptions.value.length) activeIndex.value = -1
})

onMounted(() => {
  reportBzDiagnostics({ host: rootRef.value })
})

onBeforeUnmount(() => {
  if (typeof document === 'undefined') return
  document.removeEventListener('mousedown', handleDocumentPointerDown)
})

defineExpose({ open: openDropdown, close: closeDropdown, focus: focusTrigger })
</script>

<template>
  <div
    ref="rootRef"
    class="bz-select"
    :class="{
      'bz-select--disabled': effectiveDisabled,
      'bz-select--invalid': effectiveInvalid,
      'bz-select--open': open,
      'bz-select--multiple': multiple,
    }"
    v-bind="attrs"
    @focusin="handleFocusIn"
    @focusout="handleFocusOut"
  >
    <div
      ref="triggerRef"
      class="bz-select__trigger"
      role="combobox"
      :id="controlId"
      :tabindex="effectiveDisabled ? -1 : 0"
      aria-haspopup="listbox"
      :aria-label="ariaLabel"
      :aria-labelledby="labelledBy"
      :aria-expanded="open ? 'true' : 'false'"
      :aria-controls="listboxId"
      :aria-activedescendant="open ? activeDescendant : undefined"
      :aria-disabled="effectiveDisabled ? 'true' : undefined"
      :aria-readonly="readonly ? 'true' : undefined"
      :aria-invalid="effectiveInvalid ? 'true' : undefined"
      :aria-describedby="describedBy"
      @click="handleTriggerClick"
      @keydown="handleKeydown"
    >
      <span v-if="$slots.prefix" class="bz-select__prefix"><slot name="prefix" /></span>

      <input
        v-if="filterable && open"
        ref="searchInputRef"
        class="bz-select__search"
        type="text"
        :value="query"
        :placeholder="selectedOptions.length ? '' : placeholder"
        :disabled="effectiveDisabled"
        :aria-label="'搜索选项'"
        @click.stop
        @input="handleSearchInput"
      />

      <span v-else-if="multiple && selectedOptions.length > 0" class="bz-select__chips">
        <span v-for="option in visibleChips" :key="String(option.value)" class="bz-select__chip">
          {{ option.label }}
        </span>
        <span v-if="hiddenChipCount > 0" class="bz-select__chip bz-select__chip--count">
          +{{ hiddenChipCount }}
        </span>
      </span>

      <span
        v-else
        class="bz-select__value"
        :class="{ 'bz-select__value--placeholder': !selectedOptions.length }"
      >
        {{ selectedOptions.length ? selectedOptions[0].label : placeholder }}
      </span>

      <span v-if="loading" class="bz-select__loading" aria-hidden="true" />
      <button
        v-if="showClear"
        type="button"
        class="bz-select__clear"
        aria-label="清空"
        tabindex="-1"
        @mousedown.prevent
        @click.stop="handleClear"
      >
        ×
      </button>
      <span class="bz-select__caret" aria-hidden="true">▾</span>
    </div>

    <input type="hidden" :name="name" :value="hiddenValue" />

    <Teleport to="body">
      <div
        v-if="open"
        ref="popperRef"
        class="bz-popper"
        v-bind="appearanceAttrs"
        :style="floatingStyle"
        @mousedown.prevent
      >
        <div v-if="loading" class="bz-select__loading-state" role="status">加载中…</div>
        <ul
          :id="listboxId"
          class="bz-select__options"
          role="listbox"
          :aria-multiselectable="multiple ? 'true' : undefined"
          :aria-busy="loading ? 'true' : undefined"
          :aria-labelledby="controlId"
        >
          <li
            v-for="(option, index) in filteredOptions"
            :key="String(option.value)"
            :id="optionId(option, index)"
            class="bz-select__option"
            :class="{
              'bz-select__option--active': activeIndex === index,
              'bz-select__option--selected': isSelected(option),
              'bz-select__option--disabled': isOptionDisabled(option),
            }"
            role="option"
            :aria-selected="isSelected(option) ? 'true' : 'false'"
            :aria-disabled="isOptionDisabled(option) ? 'true' : undefined"
            @mouseenter="!isOptionDisabled(option) && (activeIndex = index)"
            @click="selectOption(option)"
          >
            <slot name="option" :option="option" :selected="isSelected(option)" :active="activeIndex === index">
              <span v-if="option.icon" class="bz-select__option-icon" aria-hidden="true">{{ option.icon }}</span>
              <span class="bz-select__option-label">{{ option.label }}</span>
            </slot>
          </li>
          <li v-if="filteredOptions.length === 0" class="bz-select__empty" role="presentation">
            <slot name="empty">{{ emptyText }}</slot>
          </li>
        </ul>
      </div>
    </Teleport>
  </div>
</template>

<style scoped>
.bz-select {
  position: relative;
  display: inline-flex;
  width: 100%;
  font-family: var(--bz-font-family-sans);
  color: var(--bz-comp-input-text);
}

.bz-select__trigger {
  display: inline-flex;
  align-items: center;
  gap: var(--bz-comp-control-gap);
  width: 100%;
  min-height: var(--bz-comp-control-height);
  padding: 0 var(--bz-comp-input-padding-x);
  background: var(--bz-comp-input-bg);
  border: var(--bz-border-width) solid var(--bz-comp-input-border);
  border-radius: var(--bz-comp-control-radius);
  font-size: var(--bz-comp-control-font-size);
  line-height: var(--bz-line-height-tight);
  cursor: pointer;
  outline: none;
  transition: border-color var(--bz-duration-fast) ease, box-shadow var(--bz-duration-fast) ease;
}

.bz-select__trigger:focus-visible,
.bz-select--open .bz-select__trigger {
  border-color: var(--bz-comp-focus-border-color);
  /* 环色必须高对比：invalid 态的 border-color 会被 .bz-select--invalid 覆盖（同为 0,2,0 且在后），
     此时外圈是唯一线索，浅色环（blue-100，1.25:1）等于没有焦点指示。 */
  box-shadow: 0 0 0 var(--bz-comp-focus-ring-width) var(--bz-comp-focus-border-color);
}

.bz-select--invalid .bz-select__trigger {
  border-color: var(--bz-comp-input-error-border);
  background: var(--bz-comp-input-error-bg);
}

.bz-select--disabled .bz-select__trigger {
  opacity: var(--bz-comp-disabled-opacity);
  cursor: var(--bz-comp-disable-cursor);
}

.bz-select__value {
  flex: 1 1 auto;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-variant-numeric: tabular-nums;
}

.bz-select__value--placeholder {
  color: var(--bz-comp-input-placeholder);
}

.bz-select__chips {
  display: inline-flex;
  flex: 1 1 auto;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--bz-comp-control-gap);
  min-width: 0;
  padding: var(--bz-space-inline-xs) 0;
}

.bz-select__chip {
  display: inline-flex;
  align-items: center;
  height: calc(var(--bz-comp-control-height) - var(--bz-space-inline-sm));
  padding: 0 var(--bz-comp-input-padding-x);
  border-radius: var(--bz-radius-chip);
  background: var(--bz-color-action-soft);
  color: var(--bz-color-action-primary);
  font-size: var(--bz-font-size-xs);
  white-space: nowrap;
}

.bz-select__chip--count {
  background: var(--bz-color-surface-subtle);
  color: var(--bz-color-text-secondary);
}

.bz-select__prefix,
.bz-select__caret {
  display: inline-flex;
  align-items: center;
  flex: 0 0 auto;
  color: var(--bz-color-text-tertiary);
  font-size: var(--bz-font-size-xs);
}

.bz-select__search {
  flex: 1 1 auto;
  min-width: 0;
  height: 100%;
  padding: 0;
  border: 0;
  outline: 0;
  background: transparent;
  color: inherit;
  font: inherit;
  font-variant-numeric: tabular-nums;
}

.bz-select__loading {
  width: var(--bz-comp-icon-size);
  height: var(--bz-comp-icon-size);
  border: var(--bz-comp-spinner-ring-width) solid currentColor;
  border-top-color: transparent;
  border-radius: var(--bz-radius-pill);
  animation: bz-select-spin 0.8s linear infinite;
}

.bz-select__clear {
  display: inline-flex;
  align-items: center;
  justify-content: center;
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

.bz-select__clear:hover {
  color: var(--bz-color-text-primary);
}

.bz-popper {
  box-sizing: border-box;
  color-scheme: light;
  min-width: 12em;
  max-width: var(--bz-comp-tooltip-max-width);
  padding: var(--bz-space-inline-xs);
  background: var(--bz-comp-popper-bg);
  border: var(--bz-border-width) solid var(--bz-comp-popper-border);
  border-radius: var(--bz-comp-popper-radius);
  box-shadow: var(--bz-comp-popper-elevation);
  font-family: var(--bz-font-family-sans);
  font-size: var(--bz-comp-control-font-size);
  line-height: var(--bz-line-height-base);
  color: var(--bz-comp-panel-text);
}

.bz-select__options {
  margin: 0;
  padding: 0;
  max-height: var(--bz-comp-select-max-height);
  overflow: auto;
  list-style: none;
}

.bz-select__option {
  display: flex;
  align-items: center;
  gap: var(--bz-comp-control-gap);
  min-height: var(--bz-comp-control-height);
  padding: 0 var(--bz-comp-input-padding-x);
  border-radius: var(--bz-comp-control-radius);
  cursor: pointer;
  font-variant-numeric: tabular-nums;
}

.bz-select__option--active {
  background: var(--bz-color-surface-hover);
}

.bz-select__option--selected {
  color: var(--bz-color-action-primary);
  font-weight: 500;
}

.bz-select__option--disabled {
  opacity: var(--bz-comp-disabled-opacity);
  cursor: var(--bz-comp-disable-cursor);
}

.bz-select__option-icon {
  flex: 0 0 auto;
}

.bz-select__option-label {
  flex: 1 1 auto;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.bz-select__loading-state,
.bz-select__empty {
  padding: var(--bz-comp-input-padding-x);
  color: var(--bz-color-text-tertiary);
  font-size: var(--bz-font-size-sm);
  text-align: center;
}

@keyframes bz-select-spin {
  to {
    transform: rotate(360deg);
  }
}

@media (prefers-reduced-motion: reduce) {
  .bz-select__loading {
    animation: none;
  }
}
</style>
