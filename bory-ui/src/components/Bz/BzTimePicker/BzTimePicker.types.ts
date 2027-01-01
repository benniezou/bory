/**
 * BzTimePicker 契约（单一来源）。
 *
 * 普查：`el-time-picker` 共 7 例，`value-format` 为 `HH:mm:ss`(6) / `HH:mm`(1)。
 * 本批不做：`arrowControl`（0 例）、`hour-step`/`minute-step`/`second-step`（0 例）、
 * `disabled-hours`/`disabled-minutes`/`disabled-seconds`（0 例）、`selectableRange`（0 例）。
 */

export type BzTimeModelValue = string | number | Date | null | undefined

export interface BzTimePickerProps {
  modelValue?: BzTimeModelValue
  /** 面板显示格式，缺省 `HH:mm:ss`；不含 `ss` 时秒列隐藏 */
  format?: string
  /** 对外模型格式；未传时输出 Date 对象 */
  valueFormat?: string
  placeholder?: string
  disabled?: boolean
  readonly?: boolean
  clearable?: boolean
  editable?: boolean
  name?: string
  id?: string
  invalid?: boolean
  /** 无障碍名，透传到底层输入框 */
  ariaLabel?: string
}

export interface BzTimePickerEmits {
  (e: 'update:modelValue', value: BzTimeModelValue): void
  (e: 'change', value: BzTimeModelValue): void
  (e: 'clear'): void
  (e: 'focus', event: FocusEvent): void
  (e: 'blur', event: FocusEvent): void
  (e: 'open'): void
  (e: 'close'): void
}

export interface BzTimePickerExpose {
  focus: () => void
  blur: () => void
  open: () => void
  close: () => void
}
