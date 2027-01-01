<script setup lang="ts">
import {
  computed,
  nextTick,
  onBeforeUnmount,
  ref,
  shallowRef,
  useAttrs,
  watch,
  type CSSProperties,
} from 'vue'
import { captureBzAppearanceAttributes, type BzAppearanceAttributes } from '../_internal/context.ts'
import { useBzFloating } from '../_internal/floating.ts'
import { nextBzId } from '../_internal/id.ts'
import { useBzFormItemContext } from '../_internal/formContext.ts'
import {
  clampTime,
  formatDateValue,
  normalizeBzDate,
  parseDateValue,
  resolveDisplayFormat,
} from '../_internal/date.ts'
import type {
  BzTimeModelValue,
  BzTimePickerEmits,
  BzTimePickerProps,
} from './BzTimePicker.types.ts'

defineOptions({ name: 'BzTimePicker', inheritAttrs: false })

const props = withDefaults(defineProps<BzTimePickerProps>(), {
  modelValue: null,
  format: undefined,
  valueFormat: undefined,
  placeholder: '请选择时间',
  disabled: false,
  readonly: false,
  clearable: false,
  editable: true,
  name: undefined,
  id: undefined,
  invalid: false,
  ariaLabel: undefined,
})

const emit = defineEmits<BzTimePickerEmits>()

const attrs = useAttrs()
const formItem = useBzFormItemContext()
const pickerId = nextBzId('bz-time-picker')
const controlId = computed(() => props.id ?? formItem?.inputId ?? pickerId)
const popperId = computed(() => `${controlId.value}-popper`)

const rootRef = ref<HTMLElement | null>(null)
const popperRef = ref<HTMLElement | null>(null)
const inputRef = ref<HTMLInputElement | null>(null)
const appearanceAttrs = ref<BzAppearanceAttributes>({})
const popperZ = ref('var(--bz-z-popover)')
const open = ref(false)

/** 定位复用 _internal/floating；层级在打开时按弹窗栈深度覆盖（BzDialog 的 overlay-z 阶梯） */
const { style: floatingStyle, update: updateFloating } = useBzFloating(rootRef, popperRef, {
  placement: 'bottom',
  open,
})

const effectiveDisabled = computed(() => props.disabled || formItem?.disabled.value || false)
const effectiveInvalid = computed(() => props.invalid || formItem?.invalid.value || false)
const inputReadonly = computed(() => props.readonly || !props.editable)
const displayFormat = computed(() => resolveDisplayFormat('time', props.format))
const showSeconds = computed(() => displayFormat.value.includes('ss'))

/**
 * 模型镜像：props 是唯一真源，但未接 `update:modelValue` 时控件要显示自己刚提交的结果。
 */
const innerValue = shallowRef<BzTimeModelValue>(props.modelValue)
watch(
  () => props.modelValue,
  (next) => {
    if (!sameValue(next, innerValue.value)) innerValue.value = next
  },
)

function sameValue(a: unknown, b: unknown): boolean {
  if (a instanceof Date || b instanceof Date) {
    return a instanceof Date && b instanceof Date && a.getTime() === b.getTime()
  }
  if (a === null || a === undefined || a === '') return b === null || b === undefined || b === ''
  return a === b
}

const parsed = computed(() => normalizeBzDate(innerValue.value, props.valueFormat))
const hasValue = computed(() => Boolean(parsed.value))
const displayText = computed(() => (parsed.value ? formatDateValue(parsed.value, displayFormat.value) : ''))

/** 手输缓冲：输入过程中不被模型值覆写，提交或失焦后清空 */
const typed = shallowRef<string | null>(null)
const shownText = computed(() => typed.value ?? displayText.value)

// ---------------------------------------------------------------- 列与草稿

interface TimeColumn {
  key: number
  label: string
  max: number
  values: string[]
}

const columns = computed<TimeColumn[]>(() => {
  const defs = showSeconds.value
    ? [
        { label: '小时', max: 23 },
        { label: '分钟', max: 59 },
        { label: '秒', max: 59 },
      ]
    : [
        { label: '小时', max: 23 },
        { label: '分钟', max: 59 },
      ]
  return defs.map((def, key) => ({
    key,
    label: def.label,
    max: def.max,
    values: Array.from({ length: def.max + 1 }, (_, value) => pad(value)),
  }))
})

/** 面板草稿：打开时取模型值（无模型则 00:00:00），键盘只改草稿，点击/Enter 才提交 */
const draft = ref<[number, number, number]>([0, 0, 0])
const activeCol = ref(0)

function pad(value: number): string {
  return String(value).padStart(2, '0')
}

function draftAt(col: number): number {
  return clampTime(draft.value[col], col === 0 ? 23 : 59)
}

function setDraft(col: number, value: number): void {
  const next: [number, number, number] = [draft.value[0], draft.value[1], draft.value[2]]
  next[col] = clampTime(value, col === 0 ? 23 : 59)
  draft.value = next
}

function optionId(col: number, value: string): string {
  return `${popperId.value}-c${col}-${value}`
}

/**
 * 焦点模型：`aria-activedescendant`。浮层 Teleport 到 body 后不在 `[data-bz-dialog-order]`
 * 容器内，BzDialog 的全局 `focusin` 守卫会抢焦点，因此面板内不设任何 Tab 停靠点。
 */
const activeDescendant = computed<string | undefined>(() =>
  open.value ? optionId(activeCol.value, pad(draftAt(activeCol.value))) : undefined,
)

// ---------------------------------------------------------------- 提交

function commitDate(): Date {
  const base = parsed.value ?? new Date()
  return new Date(
    base.getFullYear(),
    base.getMonth(),
    base.getDate(),
    draftAt(0),
    draftAt(1),
    showSeconds.value ? draftAt(2) : 0,
    0,
  )
}

function serialize(date: Date): BzTimeModelValue {
  return props.valueFormat ? formatDateValue(date, props.valueFormat) : date
}

function commitNow(): void {
  const next = serialize(commitDate())
  innerValue.value = next
  emit('update:modelValue', next)
  emit('change', next)
}

// ---------------------------------------------------------------- 开合

/**
 * 弹层层级：`--bz-z-popover`(2000) 低于 `--bz-z-dialog`(2100)，
 * 在 BzDialog 里必须按弹窗栈深度抬一层。
 */
function resolvePopperZ(): string {
  const host = rootRef.value?.closest('[data-bz-dialog-order]')
  if (!host) return 'var(--bz-z-popover)'
  const order = Number(host.getAttribute('data-bz-dialog-order'))
  if (!Number.isFinite(order)) return 'var(--bz-z-popover)'
  return `calc(var(--bz-comp-overlay-z) + var(--bz-comp-overlay-z-step) * ${order + 1})`
}

function openPanel(): void {
  if (open.value || effectiveDisabled.value || props.readonly) return
  const source = parsed.value ?? new Date()
  draft.value = parsed.value
    ? [source.getHours(), source.getMinutes(), source.getSeconds()]
    : [0, 0, 0]
  activeCol.value = 0
  typed.value = null
  appearanceAttrs.value = captureBzAppearanceAttributes(rootRef.value)
  popperZ.value = resolvePopperZ()
  open.value = true
  emit('open')
  void nextTick(() => {
    updateFloating()
    scrollActiveIntoView()
    inputRef.value?.focus()
  })
}

function close(): void {
  if (!open.value) return
  open.value = false
  typed.value = null
  emit('close')
}

function toggle(): void {
  if (open.value) close()
  else openPanel()
}

function handleTriggerClick(): void {
  if (effectiveDisabled.value || props.readonly) return
  toggle()
}

function scrollActiveIntoView(): void {
  const host = popperRef.value?.querySelector<HTMLElement>(`[data-bz-time-col="${activeCol.value}"]`)
  const item = host?.querySelector<HTMLElement>(`[data-bz-time-value="${pad(draftAt(activeCol.value))}"]`)
  if (!host || !item) return
  const center = (host.clientHeight || 0) / 2 - (item.clientHeight || 0) / 2
  host.scrollTop = (item.offsetTop || 0) - (host.offsetTop || 0) + center
}

// ---------------------------------------------------------------- 选择

function handleOptionClick(col: number, raw: string): void {
  activeCol.value = col
  setDraft(col, Number.parseInt(raw, 10))
  // EP 语义：点分量即时提交，面板保持打开（用户常连续调多个字段）
  commitNow()
}

// ---------------------------------------------------------------- 键盘

function stepColumn(delta: number): void {
  const last = columns.value.length - 1
  activeCol.value = Math.min(last, Math.max(0, activeCol.value + delta))
  scrollActiveIntoView()
}

function stepValue(delta: number): void {
  setDraft(activeCol.value, draftAt(activeCol.value) + delta)
  scrollActiveIntoView()
}

function gotoColumnEdge(toEnd: boolean): void {
  const max = columns.value[activeCol.value]?.max ?? 59
  setDraft(activeCol.value, toEnd ? max : 0)
  scrollActiveIntoView()
}

/**
 * Tab 驻留：面板内没有可聚焦节点（选项无 tabindex），
 * 因此 Tab 直接收起面板并把焦点留在触发框，不泄漏到页面其它位置。
 */
function handleKeydown(event: KeyboardEvent): void {
  if (effectiveDisabled.value) return
  const key = event.key
  if (key === 'Escape') {
    if (open.value) {
      event.preventDefault()
      event.stopPropagation()
      close()
      inputRef.value?.focus()
    }
    return
  }
  if (key === 'Tab') {
    if (open.value) {
      event.preventDefault()
      close()
      inputRef.value?.focus()
    }
    return
  }
  if (!open.value) {
    if (key === 'ArrowDown' || key === 'ArrowUp' || key === 'Enter') {
      event.preventDefault()
      openPanel()
    }
    return
  }
  switch (key) {
    case 'ArrowLeft':
      event.preventDefault()
      stepColumn(-1)
      break
    case 'ArrowRight':
      event.preventDefault()
      stepColumn(1)
      break
    case 'ArrowUp':
      event.preventDefault()
      stepValue(-1)
      break
    case 'ArrowDown':
      event.preventDefault()
      stepValue(1)
      break
    case 'PageUp':
      event.preventDefault()
      stepValue(-10)
      break
    case 'PageDown':
      event.preventDefault()
      stepValue(10)
      break
    case 'Home':
      event.preventDefault()
      gotoColumnEdge(false)
      break
    case 'End':
      event.preventDefault()
      gotoColumnEdge(true)
      break
    case 'Enter':
      event.preventDefault()
      commitNow()
      close()
      break
    default:
      break
  }
}

// ---------------------------------------------------------------- 手输解析

function parseTyped(text: string): Date | null {
  if (!text.trim()) return null
  return parseDateValue(text, props.valueFormat ?? displayFormat.value)
}

function handleInputEvent(event: Event): void {
  const target = event.target as HTMLInputElement | null
  typed.value = target?.value ?? ''
}

function handleCommitInput(): void {
  const text = typed.value ?? ''
  typed.value = null
  if (!text.trim()) return
  const date = parseTyped(text)
  if (!date) return
  draft.value = [date.getHours(), date.getMinutes(), date.getSeconds()]
  const next = serialize(date)
  innerValue.value = next
  emit('update:modelValue', next)
  emit('change', next)
}

// ---------------------------------------------------------------- 清空 / 焦点 / 外部点击

const showClear = computed(
  () => props.clearable && hasValue.value && !effectiveDisabled.value && !props.readonly,
)

function handleClear(): void {
  // EP 契约：清空统一提交 null
  innerValue.value = null
  emit('update:modelValue', null)
  emit('change', null)
  emit('clear')
  typed.value = null
  close()
}

function handleFocusIn(event: FocusEvent): void {
  emit('focus', event)
}

function handleFocusOut(event: FocusEvent): void {
  const next = event.relatedTarget as Node | null
  if (next && (rootRef.value?.contains(next) || popperRef.value?.contains(next))) return
  typed.value = null
  emit('blur', event)
}

function handleOutsideMousedown(event: MouseEvent): void {
  const target = event.target as Node | null
  if (!target) return
  if (rootRef.value?.contains(target) || popperRef.value?.contains(target)) return
  close()
}

watch(open, (isOpen) => {
  if (typeof document === 'undefined') return
  if (isOpen) document.addEventListener('mousedown', handleOutsideMousedown, true)
  else document.removeEventListener('mousedown', handleOutsideMousedown, true)
})

onBeforeUnmount(() => {
  if (typeof document !== 'undefined') {
    document.removeEventListener('mousedown', handleOutsideMousedown, true)
  }
})

const popperStyle = computed<CSSProperties>(() => ({
  ...floatingStyle.value,
  zIndex: popperZ.value,
}))

const rootClass = computed(() => ({
  'bz-time-picker--disabled': effectiveDisabled.value,
  'bz-time-picker--readonly': props.readonly,
  'bz-time-picker--invalid': effectiveInvalid.value,
  'bz-time-picker--open': open.value,
}))

/** 原生属性透传：`data-*` / `aria-*` 落到底层 input */
const passthroughAttrs = computed<Record<string, unknown>>(() => {
  const out: Record<string, unknown> = {}
  const explicit = new Set([
    'class',
    'style',
    'id',
    'name',
    'placeholder',
    'readonly',
    'disabled',
    'autocomplete',
    'aria-label',
    'aria-expanded',
    'aria-controls',
    'aria-haspopup',
    'aria-activedescendant',
    'aria-invalid',
    'aria-describedby',
  ])
  for (const [key, item] of Object.entries(attrs)) {
    if (explicit.has(key)) continue
    out[key] = item
  }
  const describedBy = [formItem?.describedBy.value, attrs['aria-describedby']]
    .filter((id): id is string => typeof id === 'string' && id.length > 0)
    .join(' ')
  if (describedBy) out['aria-describedby'] = describedBy
  return out
})

defineExpose({
  focus: () => inputRef.value?.focus(),
  blur: () => inputRef.value?.blur(),
  open: openPanel,
  close,
})
</script>

<template>
  <div
    ref="rootRef"
    class="bz-time-picker"
    :class="rootClass"
    @click="handleTriggerClick"
    @keydown="handleKeydown"
  >
    <div class="bz-time-picker__field">
      <input
        ref="inputRef"
        class="bz-time-picker__input"
        type="text"
        autocomplete="off"
        v-bind="passthroughAttrs"
        :id="controlId"
        :name="name"
        :value="shownText"
        :placeholder="placeholder"
        :disabled="effectiveDisabled"
        :readonly="inputReadonly"
        :aria-label="ariaLabel"
        :aria-invalid="effectiveInvalid ? 'true' : undefined"
        aria-haspopup="dialog"
        :aria-expanded="open ? 'true' : 'false'"
        :aria-controls="open ? popperId : undefined"
        :aria-activedescendant="activeDescendant"
        @focusin="handleFocusIn"
        @focusout="handleFocusOut"
        @input="handleInputEvent"
        @change="handleCommitInput"
      />
      <button
        v-if="showClear"
        type="button"
        class="bz-time-picker__clear"
        aria-label="清空时间"
        @mousedown.stop.prevent
        @click.stop="handleClear"
      >
        ✕
      </button>
      <span v-else class="bz-time-picker__icon" aria-hidden="true">◷</span>
    </div>

    <Teleport to="body">
      <div
        v-if="open"
        :id="popperId"
        ref="popperRef"
        class="bz-popper bz-time-popper"
        role="dialog"
        aria-label="选择时间面板"
        v-bind="appearanceAttrs"
        :style="popperStyle"
        @mousedown.prevent
      >
        <div class="bz-time-popper__columns">
          <ul
            v-for="col in columns"
            :key="col.key"
            class="bz-time-picker__column"
            role="listbox"
            :data-bz-time-col="col.key"
            :aria-label="col.label"
          >
            <li
              v-for="value in col.values"
              :id="optionId(col.key, value)"
              :key="value"
              class="bz-time-picker__option"
              :class="{
                'bz-time-picker__option--selected': value === pad(draftAt(col.key)),
                'bz-time-picker__option--active':
                  col.key === activeCol && value === pad(draftAt(col.key)),
              }"
              role="option"
              :data-bz-time-value="value"
              :aria-selected="value === pad(draftAt(col.key)) ? 'true' : 'false'"
              :aria-label="`${col.label} ${value}`"
              @click="handleOptionClick(col.key, value)"
            >
              {{ value }}
            </li>
          </ul>
        </div>
      </div>
    </Teleport>
  </div>
</template>

<style scoped>
.bz-time-picker {
  position: relative;
  display: inline-flex;
  width: 100%;
  font-family: var(--bz-font-family-sans);
  color: var(--bz-comp-input-text);
}

/* 触发框与 BzInput 同轴：高度/内距/圆角/字号只用控件层权威令牌 */
.bz-time-picker__field {
  display: inline-flex;
  align-items: center;
  gap: var(--bz-comp-control-gap);
  width: 100%;
  height: var(--bz-comp-control-height);
  padding: 0 var(--bz-comp-control-padding-x);
  background: var(--bz-comp-input-bg);
  border: var(--bz-border-width) solid var(--bz-comp-input-border);
  border-radius: var(--bz-comp-control-radius);
  box-sizing: border-box;
  font-size: var(--bz-comp-control-font-size);
  line-height: var(--bz-line-height-tight);
  cursor: pointer;
  transition:
    border-color var(--bz-duration-fast) ease,
    box-shadow var(--bz-duration-fast) ease;
}

.bz-time-picker:focus-within .bz-time-picker__field,
.bz-time-picker--open .bz-time-picker__field {
  border-color: var(--bz-comp-focus-border-color);
  box-shadow: 0 0 0 var(--bz-comp-focus-ring-width) var(--bz-comp-focus-border-color);
}

.bz-time-picker__input {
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
  cursor: inherit;
}

.bz-time-picker__input::placeholder {
  color: var(--bz-comp-input-placeholder);
}

.bz-time-picker__icon {
  display: inline-flex;
  align-items: center;
  flex: 0 0 auto;
  color: var(--bz-color-text-tertiary);
  font-size: var(--bz-font-size-xs);
}

.bz-time-picker__clear {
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

.bz-time-picker__clear:hover {
  color: var(--bz-color-text-primary);
}

.bz-time-picker__clear:focus-visible {
  outline: var(--bz-comp-focus-ring-width) solid var(--bz-comp-focus-border-color);
  outline-offset: var(--bz-space-inline-xs);
}

/* 状态只动颜色，不动尺寸 */
.bz-time-picker--invalid .bz-time-picker__field {
  border-color: var(--bz-comp-input-error-border);
  background: var(--bz-comp-input-error-bg);
}

.bz-time-picker--readonly .bz-time-picker__field {
  background: var(--bz-comp-readonly-bg);
}

.bz-time-picker--disabled .bz-time-picker__field {
  opacity: var(--bz-comp-disabled-opacity);
  cursor: var(--bz-comp-disable-cursor);
}

.bz-time-popper {
  box-sizing: border-box;
  color-scheme: light;
  padding: var(--bz-space-inline-sm);
  background: var(--bz-comp-popper-bg);
  border: var(--bz-border-width) solid var(--bz-comp-popper-border);
  border-radius: var(--bz-comp-popper-radius);
  box-shadow: var(--bz-comp-popper-elevation);
  font-family: var(--bz-font-family-sans);
  font-size: var(--bz-comp-control-font-size);
  line-height: var(--bz-line-height-base);
  color: var(--bz-comp-panel-text);
}

.bz-time-popper__columns {
  display: flex;
  align-items: flex-start;
  gap: var(--bz-comp-timepicker-columns-gap);
}

.bz-time-picker__column {
  flex: 0 0 auto;
  width: var(--bz-comp-timepicker-column-width);
  height: var(--bz-comp-timepicker-column-height);
  margin: 0;
  padding: 0;
  list-style: none;
  overflow-y: auto;
  scrollbar-width: thin;
  border-inline: var(--bz-border-width) solid transparent;
}

.bz-time-picker__column + .bz-time-picker__column {
  border-inline-start-color: var(--bz-color-border-subtle);
}

.bz-time-picker__option {
  display: flex;
  align-items: center;
  justify-content: center;
  height: var(--bz-comp-timepicker-item-height);
  margin: 0 var(--bz-space-inline-xs);
  border-radius: var(--bz-radius-control);
  font-variant-numeric: tabular-nums;
  cursor: pointer;
}

.bz-time-picker__option:hover {
  background: var(--bz-color-surface-hover);
}

.bz-time-picker__option--selected {
  background: var(--bz-color-action-soft);
  color: var(--bz-color-action-primary);
  font-weight: 500;
}

.bz-time-picker__option--active {
  box-shadow: inset 0 0 0 var(--bz-border-width) var(--bz-color-action-primary);
}
</style>
