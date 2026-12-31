export type BzRadioGroupValue = string | number | boolean

/** 按钮形态（替代 el-radio-button）的单选项定义 */
export interface BzRadioOption {
  label: string
  value: BzRadioGroupValue
  disabled?: boolean
}

export interface BzRadioGroupProps {
  modelValue?: BzRadioGroupValue
  disabled?: boolean
  invalid?: boolean
  name?: string
  /**
   * 数据驱动的选项列表：传入后本组件渲染「按钮形态」（T-19），
   * 不传则保持原有 slot + <BzRadio> 形态不变（向后兼容）。
   */
  options?: readonly BzRadioOption[]
  /** 仅在 options 模式下生效：按钮形态与纯文字形态 */
  buttonMode?: boolean
}

export interface BzRadioGroupEmits {
  (e: 'update:modelValue', value: BzRadioGroupValue): void
  (e: 'change', value: BzRadioGroupValue): void
}
