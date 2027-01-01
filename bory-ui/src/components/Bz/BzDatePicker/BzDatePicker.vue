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
  addDays,
  addMonths,
  buildMonthGrid,
  clampTime,
  clampWeekStart,
  dayAriaLabel,
  formatDateValue,
  isInRange,
  isSameDay,
  isSameMonth,
  monthAriaLabel,
  normalizeBzDate,
  normalizeBzDateRange,
  orderDateRange,
  parseDateValue,
  resolveDisplayFormat,
  startOfDay,
  startOfMonth,
  weekDayLabels,
} from '../_internal/date.ts'
import type {
  BzDateModelValue,
  BzDateRangeModelValue,
  BzDatePickerEmits,
  BzDatePickerModelValue,
  BzDatePickerProps,
} from './BzDatePicker.types.ts'

defineOptions({ name: 'BzDatePicker', inheritAttrs: false })

const props = withDefaults(defineProps<BzDatePickerProps>(), {
  modelValue: null,
  type: 'date',
  format: undefined,
  valueFormat: undefined,
  placeholder: '请选择日期',
  startPlaceholder: '开始日期',
  endPlaceholder: '结束日期',
  rangeSeparator: '-',
  disabled: false,
  readonly: false,
  clearable: false,
  editable: true,
  unlinkPanels: false,
  defaultValue: null,
  disabledDate: undefined,
  firstDayOfWeek: 1,
  name: undefined,
  id: undefined,
  invalid: false,
  ariaLabel: undefined,
})

const emit = defineEmits<BzDatePickerEmits>()

const attrs = useAttrs()
const formItem = useBzFormItemContext()
const pickerId = nextBzId('bz-date-picker')
const controlId = computed(() => props.id ?? formItem?.inputId ?? pickerId)
const popperId = computed(() => `${controlId.value}-popper`)

const rootRef = ref<HTMLElement | null>(null)
const popperRef = ref<HTMLElement | null>(null)
const startInputRef = ref<HTMLInputElement | null>(null)
const endInputRef = ref<HTMLInputElement | null>(null)
const appearanceAttrs = ref<BzAppearanceAttributes>({})
const popperZ = ref('var(--bz-z-popover)')
const open = ref(false)

/** 弹层定位复用 _internal/floating：placement 自适应视口，层级在打开时按弹窗栈深度覆盖 */
const { style: floatingStyle, update: updateFloating } = useBzFloating(rootRef, popperRef, {
  placement: 'bottom',
  open,
})

const effectiveDisabled = computed(() => props.disabled || formItem?.disabled.value || false)
const effectiveInvalid = computed(() => props.invalid || formItem?.invalid.value || false)
/** `readonly` = 整个控件只读（面板也不开）；`editable=false` = 只是不给手输，面板照开（EP 语义） */
const inputReadonly = computed(() => props.readonly || !props.editable)

const isRangeType = computed(() => props.type === 'daterange' || props.type === 'datetimerange')
const showTime = computed(() => props.type === 'datetime' || props.type === 'datetimerange')
const monthView = computed(() => props.type === 'month')
const displayFormat = computed(() => resolveDisplayFormat(props.type, props.format))
const firstDay = computed(() => clampWeekStart(props.firstDayOfWeek))
const weekLabels = computed(() => weekDayLabels(firstDay.value))

/**
 * 模型镜像：props 是唯一真源，但父组件未接 `update:modelValue`（或非受控用法）时
 * 控件必须显示自己刚提交的结果，否则会出现「点了日期输入框还是旧值」。
 * props 一旦变化（内容不同）立即以 props 为准。
 */
const innerValue = shallowRef<BzDatePickerModelValue>(props.modelValue)
watch(
  () => props.modelValue,
  (next) => {
    if (!sameValue(next, innerValue.value)) innerValue.value = next
  },
)
const value = computed(() => innerValue.value)

function sameValue(a: unknown, b: unknown): boolean {
  if (Array.isArray(a) || Array.isArray(b)) {
    if (!Array.isArray(a) || !Array.isArray(b) || a.length !== b.length) return false
    return a.every((item, index) => sameValue(item, (b as unknown[])[index]))
  }
  if (a instanceof Date || b instanceof Date) {
    return a instanceof Date && b instanceof Date && a.getTime() === b.getTime()
  }
  if (a === null || a === undefined || a === '') return b === null || b === undefined || b === ''
  return a === b
}

const parsedSingle = computed(() =>
  isRangeType.value ? null : normalizeBzDate(value.value as BzDateModelValue, props.valueFormat),
)
const parsedRange = computed<[Date | null, Date | null] | null>(() =>
  isRangeType.value ? normalizeBzDateRange(value.value, props.valueFormat) : null,
)
const hasValue = computed(() => (isRangeType.value ? Boolean(parsedRange.value) : Boolean(parsedSingle.value)))

function formatDisplay(date: Date | null): string {
  return date ? formatDateValue(date, displayFormat.value) : ''
}

const displayTexts = computed<string[]>(() => {
  if (isRangeType.value) {
    const range = parsedRange.value
    return [formatDisplay(range?.[0] ?? null), formatDisplay(range?.[1] ?? null)]
  }
  return [formatDisplay(parsedSingle.value)]
})

/** 手输缓冲：只在输入/提交解析后清空，避免输入过程中被模型值反向覆写 */
const typed = shallowRef<[string, string] | null>(null)
const startText = computed(() => typed.value?.[0] ?? displayTexts.value[0] ?? '')
const endText = computed(() => typed.value?.[1] ?? displayTexts.value[1] ?? '')

// ---------------------------------------------------------------- 面板状态

const today = computed(() => new Date())
const leftMonth = ref(startOfDay(new Date()))
const rightMonthOwn = ref(startOfDay(new Date()))
const linkedGap = ref(1)
const activeDate = ref<Date | null>(null)
const draft = ref<[Date | null, Date | null] | null>(null)
const picking = ref(false)
const hoverDay = ref<Date | null>(null)
const draftTime = ref<[number, number, number]>([0, 0, 0])
const draftStartTime = ref<[number, number, number]>([0, 0, 0])
const draftEndTime = ref<[number, number, number]>([0, 0, 0])

const rightMonth = computed(() =>
  isRangeType.value && !props.unlinkPanels
    ? addMonths(leftMonth.value, linkedGap.value)
    : rightMonthOwn.value,
)

interface PanelView {
  index: number
  month: Date
  title: string
  weeks: Date[][]
  months: number[]
}

const panelViews = computed<PanelView[]>(() => {
  const months = isRangeType.value ? [leftMonth.value, rightMonth.value] : [leftMonth.value]
  return months.map((month, index) => {
    const weeks: Date[][] = []
    if (!monthView.value) {
      const cells = buildMonthGrid(month.getFullYear(), month.getMonth() + 1, firstDay.value)
      for (let row = 0; row < 6; row += 1) weeks.push(cells.slice(row * 7, row * 7 + 7))
    }
    return {
      index,
      month,
      title: monthView.value
        ? `${month.getFullYear()}年`
        : `${month.getFullYear()}年${month.getMonth() + 1}月`,
      weeks,
      months: monthView.value ? [1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12] : [],
    }
  })
})

const rangeState = computed<[Date | null, Date | null] | null>(() => {
  if (!isRangeType.value) return null
  if (picking.value && draft.value) {
    return hoverDay.value ? orderDateRange(draft.value[0], hoverDay.value) : draft.value
  }
  return draft.value ?? parsedRange.value
})

// ---------------------------------------------------------------- 工具

function dayIso(date: Date): string {
  return formatDateValue(date, 'YYYY-MM-DD')
}

function withTime(date: Date, time: [number, number, number]): Date {
  return new Date(date.getFullYear(), date.getMonth(), date.getDate(), time[0], time[1], time[2], 0)
}

function timeOf(date: Date | null | undefined): [number, number, number] {
  if (!date) return [0, 0, 0]
  return [date.getHours(), date.getMinutes(), date.getSeconds()]
}

/** 面板内时间行的当前值：range 按面板序号取起点/终点草稿，单值用 draftTime */
function timeRowFor(panelIndex: number): [number, number, number] {
  if (isRangeType.value) return panelIndex === 1 ? draftEndTime.value : draftStartTime.value
  return draftTime.value
}

function setTimeField(panelIndex: number, field: number, raw: string): void {
  const row: [number, number, number] = [timeRowFor(panelIndex)[0], timeRowFor(panelIndex)[1], timeRowFor(panelIndex)[2]]
  row[field] = clampTime(Number.parseInt(raw, 10), field === 0 ? 23 : 59)
  if (isRangeType.value) {
    if (panelIndex === 1) draftEndTime.value = row
    else draftStartTime.value = row
    return
  }
  draftTime.value = row
}

function panelTimeInput(panelIndex: number, field: number, event: Event): void {
  const target = event.target as HTMLInputElement | null
  setTimeField(panelIndex, field, target?.value ?? '')
}

function padTimePart(row: [number, number, number], field: number): string {
  return String(row[field]).padStart(2, '0')
}

function serialize(date: Date | null): BzDateModelValue {
  if (!date) return null
  return props.valueFormat ? formatDateValue(date, props.valueFormat) : date
}

function serializeRange(range: [Date | null, Date | null] | null): BzDateRangeModelValue {
  return [serialize(range?.[0] ?? null), serialize(range?.[1] ?? null)]
}

function isBlocked(date: Date): boolean {
  if (!props.disabledDate) return false
  // EP 契约：回调入参是本地零点的 Date 对象，业务可直接复用现有 `:disabled-date`
  return props.disabledDate(startOfDay(date)) === true
}

function monthsBetween(from: Date, to: Date): number {
  return (to.getFullYear() - from.getFullYear()) * 12 + (to.getMonth() - from.getMonth())
}

function isSelectedDay(date: Date): boolean {
  if (isRangeType.value) {
    const range = rangeState.value
    return Boolean(range && isInRange(date, range[0], range[1]) && (range[0] || range[1]))
  }
  return isSameDay(date, parsedSingle.value)
}

function isRangeEdge(date: Date, edge: 0 | 1): boolean {
  const range = rangeState.value
  if (!range) return false
  const target = range[edge]
  return Boolean(target && isSameDay(date, target))
}

function cellClass(date: Date, muted: boolean): Record<string, boolean> {
  return {
    'bz-date-table__cell--muted': muted,
    'bz-date-table__cell--today': isSameDay(date, today.value),
    'bz-date-table__cell--selected': isSelectedDay(date),
    'bz-date-table__cell--active': isSameDay(date, activeDate.value),
    'bz-date-table__cell--disabled': isBlocked(date),
    'bz-date-table__cell--start': isRangeEdge(date, 0),
    'bz-date-table__cell--end': isRangeEdge(date, 1),
    'bz-date-table__cell--in-range': inRangeStrict(date),
  }
}

function inRangeStrict(date: Date): boolean {
  if (!isRangeType.value) return false
  const range = rangeState.value
  if (!range || (!range[0] && !range[1])) return false
  return isInRange(date, range[0], range[1])
}

/** month 视图的选中项（range 不存在 month 视图，取左端点兜底） */
const selectedDate = computed(() =>
  isRangeType.value ? parsedRange.value?.[0] ?? null : parsedSingle.value,
)
const selectedYear = computed(() => selectedDate.value?.getFullYear() ?? -1)
const selectedMonth = computed(() => (selectedDate.value ? selectedDate.value.getMonth() + 1 : -1))
/** month 视图的焦点项（键盘移动的高亮月；无焦点时用 -1 占位，永不匹配真实月份） */
const activeYear = computed(() => activeDate.value?.getFullYear() ?? -1)
const activeMonth = computed(() => (activeDate.value ? activeDate.value.getMonth() + 1 : -1))

function cellDomId(panelIndex: number, date: Date): string {
  return `${popperId.value}-d${panelIndex}-${dayIso(date)}`
}

function monthDomId(panelIndex: number, year: number, month: number): string {
  return `${popperId.value}-m${panelIndex}-${year}-${month}`
}

/**
 * 焦点模型：`aria-activedescendant`。
 * 浮层 Teleport 到 body 后不在 `[data-bz-dialog-order]` 容器内，BzDialog 的全局
 * `focusin` 守卫会把焦点抢回对话框面板；因此浮层内一个 Tab 停靠点都不放，
 * 键盘焦点始终留在触发框，网格高亮靠 activedescendant 表达。
 */
const activeDescendant = computed<string | undefined>(() => {
  if (!open.value || !activeDate.value) return undefined
  const date = activeDate.value
  if (monthView.value) {
    return monthDomId(0, leftMonth.value.getFullYear(), date.getMonth() + 1)
  }
  return cellDomId(0, date)
})

// ---------------------------------------------------------------- 提交

function commit(next: BzDatePickerModelValue): void {
  innerValue.value = next
  emit('update:modelValue', next)
  emit('change', next)
}

function commitSingle(date: Date): void {
  commit(serialize(date))
}

function commitRange(range: [Date | null, Date | null]): void {
  commit(serializeRange(range))
}

// ---------------------------------------------------------------- 开合

function resolveAnchor(): Date {
  const fallback = props.defaultValue
  if (isRangeType.value) {
    const range = parsedRange.value
    if (range?.[0]) return range[0]
    if (range?.[1]) return range[1]
    const preset = normalizeBzDateRange(fallback as BzDateRangeModelValue, props.valueFormat)
    if (preset?.[0]) return preset[0]
  } else {
    if (parsedSingle.value) return parsedSingle.value
    const preset = normalizeBzDate(fallback as BzDateModelValue, props.valueFormat)
    if (preset) return preset
  }
  return new Date()
}

/**
 * 弹层层级：`--bz-z-popover`(2000) 低于 `--bz-z-dialog`(2100)，
 * 在 BzDialog 里必须按弹窗栈深度抬一层，语义与 BzDialog 的 overlay-z 阶梯一致。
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
  const anchor = resolveAnchor()
  leftMonth.value = startOfMonth(anchor)
  const end = parsedRange.value?.[1]
  rightMonthOwn.value = end && !isSameMonth(end, anchor) ? startOfMonth(end) : addMonths(leftMonth.value, 1)
  linkedGap.value = Math.max(1, monthsBetween(leftMonth.value, rightMonthOwn.value))
  activeDate.value = startOfDay(anchor)
  draft.value = parsedRange.value ? [...parsedRange.value] : null
  picking.value = false
  hoverDay.value = null
  draftTime.value = timeOf(parsedSingle.value)
  draftStartTime.value = timeOf(parsedRange.value?.[0])
  draftEndTime.value = timeOf(parsedRange.value?.[1])
  typed.value = null
  appearanceAttrs.value = captureBzAppearanceAttributes(rootRef.value)
  popperZ.value = resolvePopperZ()
  open.value = true
  emit('open')
  void nextTick(() => {
    updateFloating()
    startInputRef.value?.focus()
  })
}

function close(): void {
  if (!open.value) return
  open.value = false
  typed.value = null
  draft.value = null
  picking.value = false
  hoverDay.value = null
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

function handleNow(): void {
  const now = new Date()
  if (isRangeType.value) {
    commitRange([withTime(now, timeOf(now)), withTime(now, timeOf(now))])
  } else {
    commitSingle(showTime.value ? now : startOfDay(now))
  }
  close()
}

function handleConfirm(): void {
  if (isRangeType.value) {
    const range = draft.value
    if (range?.[0] && range[1]) commitRange([withTime(range[0], draftStartTime.value), withTime(range[1], draftEndTime.value)])
    close()
    return
  }
  const base = activeDate.value ?? parsedSingle.value ?? new Date()
  commitSingle(showTime.value ? withTime(base, draftTime.value) : base)
  close()
}

// ---------------------------------------------------------------- 选择

function handleDayClick(day: Date): void {
  if (isBlocked(day)) return
  activeDate.value = startOfDay(day)
  if (isRangeType.value) {
    handleRangePick(day)
    return
  }
  leftMonth.value = startOfMonth(day)
  // EP 语义：datetime 点日期只换年月日，原有时分秒保留，面板保持打开等待「确定」
  commitSingle(showTime.value ? withTime(day, draftTime.value) : day)
  if (!showTime.value) close()
}

/** month 型输出固定为当月 1 日零点（配合 `YYYY-MM` 即得 `YYYY-MM`） */
function handleMonthClick(year: number, month: number): void {
  const picked = new Date(year, month - 1, 1, 0, 0, 0, 0)
  activeDate.value = picked
  leftMonth.value = startOfMonth(picked)
  commit(serialize(picked))
  close()
}

/** EP panel-date-range 语义：第一次点定起点，第二次点定终点，端点倒挂自动互换 */
function handleRangePick(day: Date): void {
  if (!picking.value) {
    picking.value = true
    draft.value = [withTime(day, draftStartTime.value), null]
    return
  }
  picking.value = false
  const from = draft.value?.[0] ?? day
  const start = withTime(from, draftStartTime.value)
  const end = withTime(day, draftEndTime.value)
  const ordered = orderDateRange(start, end)
  draft.value = ordered
  if (!showTime.value) {
    if (ordered) commitRange(ordered)
    close()
  }
}

// ---------------------------------------------------------------- 翻页 / 键盘

function moveActiveMonths(delta: number): void {
  const base = activeDate.value ?? startOfDay(new Date())
  activeDate.value = addMonths(base, delta)
  leftMonth.value = startOfMonth(activeDate.value)
}

function stepPanel(index: number, delta: number): void {
  const step = monthView.value ? delta * 12 : delta
  if (isRangeType.value) {
    if (props.unlinkPanels && index === 1) {
      rightMonthOwn.value = addMonths(rightMonthOwn.value, step)
      return
    }
    leftMonth.value = addMonths(leftMonth.value, step)
    if (props.unlinkPanels) rightMonthOwn.value = addMonths(rightMonthOwn.value, 0)
    return
  }
  moveActiveMonths(step)
}

function pickActive(): void {
  const date = activeDate.value
  if (!date) return
  if (monthView.value) {
    handleMonthClick(date.getFullYear(), date.getMonth() + 1)
    return
  }
  handleDayClick(date)
}

/** 周首 / 周末：按 firstDayOfWeek 折算，不依赖浏览器本地周起点 */
function weekEdge(toEnd: boolean): void {
  const base = activeDate.value ?? startOfDay(new Date())
  const offset = (base.getDay() - firstDay.value + 7) % 7
  const rowStart = addDays(base, -offset)
  activeDate.value = toEnd ? addDays(rowStart, 6) : rowStart
  leftMonth.value = startOfMonth(activeDate.value)
}

function moveActiveDays(delta: number): void {
  const base = activeDate.value ?? startOfDay(new Date())
  activeDate.value = addDays(base, delta)
  leftMonth.value = startOfMonth(activeDate.value)
}

/**
 * Tab 驻留：面板里没有 `[tabindex="0"]` 停靠点（BzDialog 的全局 focusin 守卫会抢焦点），
 * 只有 datetime 的时间输入是天然可聚焦节点。键盘用户 Tab 时在这些节点里循环，
 * 到边界就把焦点交回触发框并收起面板，绝不把焦点泄漏到页面其它位置。
 */
function popperStops(): HTMLElement[] {
  const host = popperRef.value
  if (!host) return []
  return Array.from(host.querySelectorAll<HTMLElement>('input:not([disabled])'))
}

function handleTab(event: KeyboardEvent): void {
  event.preventDefault()
  const stops = popperStops()
  if (!stops.length) {
    close()
    return
  }
  const inside = Boolean(popperRef.value?.contains(document.activeElement as Node | null))
  if (!inside) {
    stops[0]?.focus()
    return
  }
  const at = stops.findIndex((node) => node === document.activeElement)
  const next = event.shiftKey ? at - 1 : at + 1
  if (at < 0 || next < 0 || next >= stops.length) {
    close()
    startInputRef.value?.focus()
    return
  }
  stops[next]?.focus()
}

function handleKeydown(event: KeyboardEvent): void {
  if (effectiveDisabled.value) return
  const key = event.key
  if (key === 'Escape') {
    if (open.value) {
      event.preventDefault()
      event.stopPropagation()
      close()
      startInputRef.value?.focus()
    }
    return
  }
  if (key === 'Tab') {
    if (open.value) handleTab(event)
    return
  }
  if (!open.value) {
    if (key === 'ArrowDown' || key === 'ArrowUp' || key === 'Enter') {
      event.preventDefault()
      openPanel()
    }
    return
  }
  const step = event.shiftKey ? 12 : 1
  switch (key) {
    case 'ArrowLeft':
      event.preventDefault()
      monthView.value ? moveActiveMonths(-step) : moveActiveDays(-1)
      break
    case 'ArrowRight':
      event.preventDefault()
      monthView.value ? moveActiveMonths(step) : moveActiveDays(1)
      break
    case 'ArrowUp':
      event.preventDefault()
      monthView.value ? moveActiveMonths(-3) : moveActiveDays(-7)
      break
    case 'ArrowDown':
      event.preventDefault()
      monthView.value ? moveActiveMonths(3) : moveActiveDays(7)
      break
    case 'Home':
      event.preventDefault()
      weekEdge(false)
      break
    case 'End':
      event.preventDefault()
      weekEdge(true)
      break
    case 'PageUp':
      event.preventDefault()
      moveActiveMonths(-step)
      break
    case 'PageDown':
      event.preventDefault()
      moveActiveMonths(step)
      break
    case 'Enter':
      event.preventDefault()
      pickActive()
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

function handleInputEvent(event: Event, index: number): void {
  const target = event.target as HTMLInputElement | null
  const next: [string, string] = [
    typed.value?.[0] ?? displayTexts.value[0] ?? '',
    typed.value?.[1] ?? displayTexts.value[1] ?? '',
  ]
  next[index] = target?.value ?? ''
  typed.value = next
}

function handleCommitInput(index: number): void {
  const current = typed.value?.[index] ?? ''
  typed.value = null
  if (!isRangeType.value) {
    const date = parseTyped(current)
    if (!date) return
    commitSingle(showTime.value ? withTime(date, timeOf(date)) : startOfDay(date))
    close()
    return
  }
  const other = parsedRange.value?.[index === 0 ? 1 : 0] ?? null
  const picked = parseTyped(current)
  if (!picked && !other) return
  const ordered = orderDateRange(index === 0 ? picked : other, index === 0 ? other : picked)
  if (!ordered) return
  commitRange(ordered)
  close()
}

// ---------------------------------------------------------------- 清空 / 焦点 / 外部点击

const showClear = computed(
  () => props.clearable && hasValue.value && !effectiveDisabled.value && !props.readonly,
)

function handleClear(): void {
  // EP 契约：清空统一提交 null（range 亦然），业务侧 `value || '-'` 这类判空不用改
  commit(null)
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
  'bz-date-picker--range': isRangeType.value,
  'bz-date-picker--disabled': effectiveDisabled.value,
  'bz-date-picker--readonly': props.readonly,
  'bz-date-picker--invalid': effectiveInvalid.value,
  'bz-date-picker--open': open.value,
}))

/** 原生属性透传：`data-*` / `aria-*` 落到底层 input，尺寸类属性留在容器上由使用方决定 */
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

function ariaLabelFor(index: number): string | undefined {
  if (!props.ariaLabel) return undefined
  if (!isRangeType.value) return props.ariaLabel
  return `${props.ariaLabel}${index === 0 ? '开始' : '结束'}`
}

function placeholderFor(index: number): string {
  if (isRangeType.value) return index === 0 ? props.startPlaceholder : props.endPlaceholder
  return props.placeholder
}

function dayCellLabel(date: Date, selected: boolean): string {
  return dayAriaLabel(date, today.value, selected)
}

defineExpose({
  focus: () => startInputRef.value?.focus(),
  blur: () => startInputRef.value?.blur(),
  open: openPanel,
  close,
})
</script>

<template>
  <div
    ref="rootRef"
    class="bz-date-picker"
    :class="rootClass"
    @click="handleTriggerClick"
    @keydown="handleKeydown"
  >
    <div class="bz-date-picker__field">
      <input
        ref="startInputRef"
        class="bz-date-picker__input"
        type="text"
        autocomplete="off"
        v-bind="passthroughAttrs"
        :id="controlId"
        :name="name"
        :value="startText"
        :placeholder="placeholderFor(0)"
        :disabled="effectiveDisabled"
        :readonly="inputReadonly"
        :aria-label="ariaLabelFor(0)"
        :aria-invalid="effectiveInvalid ? 'true' : undefined"
        aria-haspopup="dialog"
        :aria-expanded="open ? 'true' : 'false'"
        :aria-controls="open ? popperId : undefined"
        :aria-activedescendant="activeDescendant"
        @focusin="handleFocusIn"
        @focusout="handleFocusOut"
        @input="handleInputEvent($event, 0)"
        @change="handleCommitInput(0)"
      />
      <template v-if="isRangeType">
        <span class="bz-date-picker__separator" aria-hidden="true">{{ rangeSeparator }}</span>
        <input
          ref="endInputRef"
          class="bz-date-picker__input"
          type="text"
          autocomplete="off"
          :value="endText"
          :placeholder="placeholderFor(1)"
          :disabled="effectiveDisabled"
          :readonly="inputReadonly"
          :aria-label="ariaLabelFor(1)"
          :aria-invalid="effectiveInvalid ? 'true' : undefined"
          aria-haspopup="dialog"
          :aria-expanded="open ? 'true' : 'false'"
          :aria-controls="open ? popperId : undefined"
          @focusin="handleFocusIn"
          @focusout="handleFocusOut"
          @input="handleInputEvent($event, 1)"
          @change="handleCommitInput(1)"
        />
      </template>
      <button
        v-if="showClear"
        type="button"
        class="bz-date-picker__clear"
        aria-label="清空日期"
        @mousedown.stop.prevent
        @click.stop="handleClear"
      >
        ✕
      </button>
      <span v-else class="bz-date-picker__icon" aria-hidden="true">▦</span>
    </div>

    <Teleport to="body">
      <div
        v-if="open"
        :id="popperId"
        ref="popperRef"
        class="bz-popper bz-date-popper"
        role="dialog"
        :aria-label="`${isRangeType ? '选择日期范围' : '选择日期'} 面板`"
        v-bind="appearanceAttrs"
        :style="popperStyle"
        @mousedown.prevent
      >
        <div class="bz-date-popper__panels">
          <div v-for="panel in panelViews" :key="panel.index" class="bz-date-panel">
            <div class="bz-date-panel__header">
              <button
                type="button"
                class="bz-date-panel__nav bz-date-panel__nav--prev"
                :aria-label="monthView ? '上一年' : '上个月'"
                @click.stop="stepPanel(panel.index, -1)"
              >
                ‹
              </button>
              <span class="bz-date-panel__title">{{ panel.title }}</span>
              <button
                type="button"
                class="bz-date-panel__nav bz-date-panel__nav--next"
                :aria-label="monthView ? '下一年' : '下个月'"
                @click.stop="stepPanel(panel.index, 1)"
              >
                ›
              </button>
            </div>

            <table v-if="monthView" class="bz-month-table" role="grid">
              <tbody>
                <tr v-for="row in [0, 1, 2, 3]" :key="row" role="row">
                  <td
                    v-for="month in panel.months.slice(row * 3, row * 3 + 3)"
                    :key="month"
                    role="gridcell"
                    class="bz-month-table__cell"
                    :class="{
                      'bz-month-table__cell--selected':
                        month === selectedMonth && panel.month.getFullYear() === selectedYear,
                      'bz-month-table__cell--active':
                        month === activeMonth && panel.month.getFullYear() === activeYear,
                      'bz-month-table__cell--current':
                        month === today.getMonth() + 1 && panel.month.getFullYear() === today.getFullYear(),
                    }"
                    :id="monthDomId(panel.index, panel.month.getFullYear(), month)"
                    :data-bz-month="`${panel.month.getFullYear()}-${String(month).padStart(2, '0')}`"
                    :aria-selected="
                      month === selectedMonth && panel.month.getFullYear() === selectedYear ? 'true' : 'false'
                    "
                    :aria-label="monthAriaLabel(panel.month.getFullYear(), month, month === selectedMonth && panel.month.getFullYear() === selectedYear)"
                    @click="handleMonthClick(panel.month.getFullYear(), month)"
                  >
                    <span class="bz-month-table__text">{{ month }} 月</span>
                  </td>
                </tr>
              </tbody>
            </table>

            <table v-else class="bz-date-table" role="grid">
              <thead>
                <tr role="row">
                  <th
                    v-for="(label, weekday) in weekLabels"
                    :key="weekday"
                    role="columnheader"
                    scope="col"
                    class="bz-date-table__weekday"
                  >
                    {{ label }}
                  </th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="(week, rowIndex) in panel.weeks" :key="rowIndex" role="row">
                  <td
                    v-for="day in week"
                    :key="dayIso(day)"
                    role="gridcell"
                    class="bz-date-table__cell"
                    :class="cellClass(day, !isSameMonth(day, panel.month))"
                    :id="cellDomId(panel.index, day)"
                    :data-bz-date="dayIso(day)"
                    :aria-selected="isSelectedDay(day) ? 'true' : 'false'"
                    :aria-current="isSameDay(day, today) ? 'date' : undefined"
                    :aria-disabled="isBlocked(day) ? 'true' : undefined"
                    :aria-label="dayCellLabel(day, isSelectedDay(day))"
                    @mouseenter="hoverDay = day"
                    @click="handleDayClick(day)"
                  >
                    <span class="bz-date-table__text">{{ day.getDate() }}</span>
                  </td>
                </tr>
              </tbody>
            </table>

            <div v-if="showTime" class="bz-date-panel__time">
              <input
                class="bz-date-picker__time-input"
                type="text"
                inputmode="numeric"
                maxlength="2"
                aria-label="小时"
                :value="padTimePart(timeRowFor(panel.index), 0)"
                :disabled="effectiveDisabled"
                @click.stop
                @input="panelTimeInput(panel.index, 0, $event)"
              />
              <span class="bz-date-panel__time-sep" aria-hidden="true">:</span>
              <input
                class="bz-date-picker__time-input"
                type="text"
                inputmode="numeric"
                maxlength="2"
                aria-label="分钟"
                :value="padTimePart(timeRowFor(panel.index), 1)"
                :disabled="effectiveDisabled"
                @click.stop
                @input="panelTimeInput(panel.index, 1, $event)"
              />
              <span class="bz-date-panel__time-sep" aria-hidden="true">:</span>
              <input
                class="bz-date-picker__time-input"
                type="text"
                inputmode="numeric"
                maxlength="2"
                aria-label="秒"
                :value="padTimePart(timeRowFor(panel.index), 2)"
                :disabled="effectiveDisabled"
                @click.stop
                @input="panelTimeInput(panel.index, 2, $event)"
              />
            </div>
          </div>
        </div>

        <div v-if="showTime" class="bz-date-popper__footer">
          <button type="button" class="bz-date-panel__link" @click.stop="handleNow">此刻</button>
          <button type="button" class="bz-date-panel__link" @click.stop="handleConfirm">确定</button>
        </div>
      </div>
    </Teleport>
  </div>
</template>

<style scoped>
.bz-date-picker {
  position: relative;
  display: inline-flex;
  width: 100%;
  font-family: var(--bz-font-family-sans);
  color: var(--bz-comp-input-text);
}

/* 触发框与 BzInput 同轴：高度/内距/圆角/字号只用控件层权威令牌 */
.bz-date-picker__field {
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

.bz-date-picker:focus-within .bz-date-picker__field,
.bz-date-picker--open .bz-date-picker__field {
  border-color: var(--bz-comp-focus-border-color);
  box-shadow: 0 0 0 var(--bz-comp-focus-ring-width) var(--bz-comp-focus-border-color);
}

.bz-date-picker__input {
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

.bz-date-picker__input::placeholder {
  color: var(--bz-comp-input-placeholder);
}

.bz-date-picker__separator {
  flex: 0 0 auto;
  color: var(--bz-color-text-tertiary);
  font-variant-numeric: tabular-nums;
}

.bz-date-picker__icon {
  display: inline-flex;
  align-items: center;
  flex: 0 0 auto;
  color: var(--bz-color-text-tertiary);
  font-size: var(--bz-font-size-xs);
}

.bz-date-picker__clear {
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

.bz-date-picker__clear:hover {
  color: var(--bz-color-text-primary);
}

.bz-date-picker__clear:focus-visible {
  outline: var(--bz-comp-focus-ring-width) solid var(--bz-comp-focus-border-color);
  outline-offset: var(--bz-space-inline-xs);
}

.bz-date-picker--invalid .bz-date-picker__field {
  border-color: var(--bz-comp-input-error-border);
  background: var(--bz-comp-input-error-bg);
}

.bz-date-picker--readonly .bz-date-picker__field {
  background: var(--bz-comp-readonly-bg);
}

/* 状态只动颜色，不动尺寸 */
.bz-date-picker--disabled .bz-date-picker__field {
  opacity: var(--bz-comp-disabled-opacity);
  cursor: var(--bz-comp-disable-cursor);
}

.bz-date-popper {
  box-sizing: border-box;
  display: flex;
  flex-direction: column;
  color-scheme: light;
  padding: var(--bz-comp-datepicker-panel-padding);
  background: var(--bz-comp-popper-bg);
  border: var(--bz-border-width) solid var(--bz-comp-popper-border);
  border-radius: var(--bz-comp-popper-radius);
  box-shadow: var(--bz-comp-popper-elevation);
  font-family: var(--bz-font-family-sans);
  font-size: var(--bz-comp-control-font-size);
  line-height: var(--bz-line-height-base);
  color: var(--bz-comp-panel-text);
}

.bz-date-popper__panels {
  display: flex;
  align-items: flex-start;
}

.bz-date-panel {
  width: var(--bz-comp-datepicker-panel-width);
}

.bz-date-panel + .bz-date-panel {
  margin-left: var(--bz-comp-datepicker-panel-padding);
  border-left: var(--bz-border-width) solid var(--bz-color-border-subtle);
}

.bz-date-panel__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: var(--bz-comp-datepicker-header-height);
}

.bz-date-panel__title {
  flex: 1 1 auto;
  text-align: center;
  font-weight: 500;
  font-variant-numeric: tabular-nums;
}

.bz-date-panel__nav {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex: 0 0 auto;
  width: var(--bz-comp-datepicker-nav-size);
  height: var(--bz-comp-datepicker-nav-size);
  padding: 0;
  border: 0;
  border-radius: var(--bz-radius-control);
  background: transparent;
  color: var(--bz-color-text-tertiary);
  font-size: var(--bz-font-size-sm);
  line-height: 1;
  cursor: pointer;
}

.bz-date-panel__nav:hover {
  color: var(--bz-color-action-primary);
  background: var(--bz-color-surface-hover);
}

.bz-date-panel__nav:focus-visible {
  outline: var(--bz-comp-focus-ring-width) solid var(--bz-comp-focus-border-color);
  outline-offset: var(--bz-space-inline-xs);
}

.bz-date-table,
.bz-month-table {
  width: 100%;
  border-collapse: collapse;
  table-layout: fixed;
}

.bz-date-table__weekday {
  padding: var(--bz-space-inline-xs) 0;
  color: var(--bz-color-text-tertiary);
  font-size: var(--bz-comp-datepicker-weekday-font-size);
  font-weight: 400;
  text-align: center;
}

/* 格子尺寸全部来自 --bz-comp-datepicker-cell-size（随密度三档），此处不出现字面值 */
.bz-date-table__cell {
  width: var(--bz-comp-datepicker-cell-size);
  height: var(--bz-comp-datepicker-cell-size);
  padding: var(--bz-comp-datepicker-cell-gap);
  text-align: center;
}

.bz-date-table__text {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 100%;
  height: 100%;
  border-radius: var(--bz-comp-datepicker-cell-radius);
  font-size: var(--bz-comp-datepicker-cell-font-size);
  font-variant-numeric: tabular-nums;
  cursor: pointer;
}

.bz-date-table__cell--muted .bz-date-table__text {
  color: var(--bz-color-text-tertiary);
}

.bz-date-table__cell--today .bz-date-table__text {
  color: var(--bz-color-action-primary);
  font-weight: 500;
  box-shadow: inset 0 0 0 var(--bz-border-width) var(--bz-color-action-soft-border);
}

.bz-date-table__cell--in-range .bz-date-table__text {
  background: var(--bz-color-action-soft);
}

.bz-date-table__cell--start .bz-date-table__text,
.bz-date-table__cell--end .bz-date-table__text,
.bz-date-table__cell--selected .bz-date-table__text {
  background: var(--bz-color-action-primary);
  color: var(--bz-color-text-inverse);
  font-weight: 500;
}

.bz-date-table__cell--active .bz-date-table__text {
  box-shadow: inset 0 0 0 var(--bz-border-width) var(--bz-color-action-primary);
}

.bz-date-table__cell--disabled {
  opacity: var(--bz-comp-disabled-opacity);
}

.bz-date-table__cell--disabled .bz-date-table__text {
  color: var(--bz-color-text-disabled);
  background: transparent;
  cursor: var(--bz-comp-disable-cursor);
}

.bz-month-table__cell {
  height: var(--bz-comp-datepicker-month-cell-height);
  padding: var(--bz-comp-datepicker-cell-gap);
  text-align: center;
}

.bz-month-table__text {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 100%;
  height: 100%;
  border-radius: var(--bz-comp-datepicker-cell-radius);
  cursor: pointer;
}

.bz-month-table__cell--current .bz-month-table__text {
  color: var(--bz-color-action-primary);
  font-weight: 500;
}

.bz-month-table__cell--selected .bz-month-table__text {
  background: var(--bz-color-action-primary);
  color: var(--bz-color-text-inverse);
}

.bz-month-table__cell--active .bz-month-table__text {
  box-shadow: inset 0 0 0 var(--bz-border-width) var(--bz-color-action-primary);
}

.bz-date-panel__time {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: var(--bz-space-inline-xs);
  height: var(--bz-comp-datepicker-time-height);
  border-top: var(--bz-border-width) solid var(--bz-color-border-subtle);
  color: var(--bz-color-text-secondary);
}

.bz-date-picker__time-input {
  width: var(--bz-comp-datepicker-time-width);
  height: 100%;
  padding: 0 var(--bz-space-inline-xs);
  border: var(--bz-border-width) solid var(--bz-comp-input-border);
  border-radius: var(--bz-radius-control);
  background: var(--bz-comp-input-bg);
  color: inherit;
  font: inherit;
  font-variant-numeric: tabular-nums;
  text-align: center;
}

.bz-date-picker__time-input:focus-visible {
  outline: var(--bz-comp-focus-ring-width) solid var(--bz-comp-focus-border-color);
  border-color: var(--bz-comp-focus-border-color);
}

.bz-date-panel__time-sep {
  color: var(--bz-color-text-tertiary);
}

.bz-date-popper__footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: var(--bz-comp-datepicker-header-height);
  border-top: var(--bz-border-width) solid var(--bz-color-border-subtle);
}

.bz-date-panel__link {
  padding: 0 var(--bz-space-inline-sm);
  border: 0;
  border-radius: var(--bz-radius-control);
  background: transparent;
  color: var(--bz-color-action-primary);
  font: inherit;
  cursor: pointer;
}

.bz-date-panel__link:hover {
  background: var(--bz-color-surface-hover);
}

.bz-date-panel__link:focus-visible {
  outline: var(--bz-comp-focus-ring-width) solid var(--bz-comp-focus-border-color);
  outline-offset: var(--bz-space-inline-xs);
}
</style>
