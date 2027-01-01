/**
 * BzDatePicker 契约（单一来源）。
 *
 * 范围由第 0 步普查决定（615→实测 654 个 `el-date-picker`）：
 * 本批实现 `date` / `datetime` / `daterange` / `datetimerange` / `month`（占 652/654 ≈ 99.7%）。
 * 本批不做：`monthrange`（1 例）、`year`/`week`/`dates`/`years`/`months`/`timerange`（0 例）、
 * `shortcuts`（0 例）、`picker-options`（0 例真实使用）、`arrowControl`（0 例）、`steps`（0 例）。
 */

export type BzDatePickerType = 'date' | 'datetime' | 'daterange' | 'datetimerange' | 'month'

/** 单值模型：业务绝大多数传 `value-format` 字符串，同时兼容 Date / 时间戳 */
export type BzDateModelValue = string | number | Date | null | undefined

/** 范围模型：允许只填一端（EP 行为一致） */
export type BzDateRangeModelValue = [BzDateModelValue, BzDateModelValue] | BzDateModelValue[] | null

export type BzDatePickerModelValue = BzDateModelValue | BzDateRangeModelValue

/** `disabled-date` 回调入参必须是本地 Date 对象（与 Element Plus 一致，业务可直接复用现有回调） */
export type BzDisabledDate = (date: Date) => boolean

export interface BzDatePickerProps {
  modelValue?: BzDatePickerModelValue
  type?: BzDatePickerType
  /** 面板显示格式（token 与 dayjs/EP 兼容：`YYYY-MM-DD HH:mm:ss`） */
  format?: string
  /** 对外模型格式；未传时按 EP 语义输出 Date 对象 */
  valueFormat?: string
  placeholder?: string
  startPlaceholder?: string
  endPlaceholder?: string
  rangeSeparator?: string
  disabled?: boolean
  readonly?: boolean
  clearable?: boolean
  /** false 时输入框只读，只能从面板选择（业务有 4 处 `:editable="false"`） */
  editable?: boolean
  /** 范围面板左右联动关闭（业务 4 处使用） */
  unlinkPanels?: boolean
  /** 无值时面板默认展示日期 */
  defaultValue?: BzDateModelValue | BzDateRangeModelValue
  disabledDate?: BzDisabledDate
  /** 0=周日 … 6=周六；默认 1（周一），对齐中文业务习惯，可传 0 复刻 EP 当前渲染 */
  firstDayOfWeek?: number
  name?: string
  id?: string
  invalid?: boolean
  /** 无障碍名；range 型自动派生「…开始 / …结束」两个输入框的可访问名 */
  ariaLabel?: string
}

export interface BzDatePickerEmits {
  (e: 'update:modelValue', value: BzDatePickerModelValue): void
  (e: 'change', value: BzDatePickerModelValue): void
  (e: 'clear'): void
  (e: 'focus', event: FocusEvent): void
  (e: 'blur', event: FocusEvent): void
  (e: 'open'): void
  (e: 'close'): void
}

export interface BzDatePickerExpose {
  focus: () => void
  blur: () => void
  open: () => void
  close: () => void
}
