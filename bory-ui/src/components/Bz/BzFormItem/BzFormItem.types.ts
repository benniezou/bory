import type { BzFormAsteriskPosition, BzFormRule, BzFormItemRule, BzFormLabelPosition, BzFormRules, BzFormTrigger } from '../BzForm/BzForm.types.ts'

export type {
  BzFormAsteriskPosition,
  BzFormLabelPosition,
  BzFormRule,
  BzFormItemRule,
  BzFormRules,
  BzFormTrigger,
}

/** EP el-form-item validate-status 等价 */
export type BzFormItemValidateStatus = '' | 'success' | 'error' | 'warning'

export interface BzFormItemProps {
  prop?: string
  label?: string
  rules?: BzFormItemRule | BzFormItemRule[]
  required?: boolean
  hint?: string
  error?: string
  /** 行级 label 宽度，覆盖表单级 labelWidth（EP el-form-item label-width） */
  labelWidth?: string
  /** 显式指定 label[for] 指向的控件 id（EP el-form-item for） */
  for?: string
  /** 手动设定校验状态（EP el-form-item validate-status） */
  validateStatus?: BzFormItemValidateStatus
  /** 行级覆盖表单级 show-message */
  showMessage?: boolean
  /** 行级覆盖表单级 inline-message */
  inlineMessage?: boolean
}
