import type { BzArrayable, BzFormRule, BzFormItemRule, BzFormRules, BzFormTrigger } from '../_internal/validation.ts'
import type { BzFormAsteriskPosition, BzFormLabelPosition } from '../_internal/formContext.ts'

export type { BzArrayable, BzFormRule, BzFormItemRule, BzFormRules, BzFormTrigger }
export type { BzFormAsteriskPosition, BzFormLabelPosition }

/** EP invalidFields / FormValidateFailure.fields 形态：prop → 错误消息数组 */
export type BzValidateFieldsError = Record<string, string[]>

/** EP validate 回调：callback(isValid, invalidFields?)；callback 形态永不 reject */
export type BzFormValidateCallback = (
  isValid: boolean,
  invalidFields?: BzValidateFieldsError,
) => void

/** EP FormValidateFailure 抛出物形态（rejectOnInvalid=true 时的 rejection 值） */
export interface BzFormValidateFailure {
  errors: Error[]
  fields: BzValidateFieldsError
}

export interface BzFormProps {
  model: Record<string, unknown>
  rules?: BzFormRules
  disabled?: boolean
  labelPosition?: BzFormLabelPosition
  labelWidth?: string
  showRequiredMark?: boolean
  /** 行内表单（EP inline） */
  inline?: boolean
  /** 整表级：是否展示校验错误消息（EP show-message，默认 true） */
  showMessage?: boolean
  /** 整表级：错误消息是否行内展示（EP inline-message，默认 false） */
  inlineMessage?: boolean
  /** 隐藏必填星号（EP hide-required-asterisk；不影响可访问必填语义） */
  hideRequiredAsterisk?: boolean
  /** 星号位置（EP require-asterisk-position，默认 start） */
  requireAsteriskPosition?: BzFormAsteriskPosition
  /** rules 变化时自动整表校验（EP validate-on-rule-change，默认 true） */
  validateOnRuleChange?: boolean
  /** 无 callback 的 validate/validateField 失败时 reject（EP 原生语义；默认 false 保持 BZ 既有 resolve<boolean> 契约） */
  rejectOnInvalid?: boolean
}

export interface BzFormEmits {
  (e: 'submit', model: Record<string, unknown>): void
  (e: 'invalid', errors: Record<string, string>): void
}

/** BzForm defineExpose 面（EP FormInstance 方法等价） */
export interface BzFormExpose {
  validate: (callback?: BzFormValidateCallback) => Promise<boolean>
  validateField: (
    props?: BzArrayable<string>,
    callback?: BzFormValidateCallback,
  ) => Promise<boolean>
  clearValidate: (props?: BzArrayable<string>) => void
  resetFields: (props?: BzArrayable<string>) => void
  scrollToField: (prop: string) => void
}

/**
 * 业务侧 `const formRef = ref<BzFormInstance>()` 的实例类型；
 * 与 EP `FormInstance` 的调用面（validate/validateField/resetFields/clearValidate/scrollToField）结构兼容。
 */
export interface BzFormInstance extends BzFormExpose {}
