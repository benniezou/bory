export type BzFormTrigger = 'blur' | 'change' | 'submit'

export interface BzFormRule {
  required?: boolean
  message?: string
  min?: number
  max?: number
  pattern?: RegExp
  validator?: (
    value: unknown,
    model: Record<string, unknown>,
  ) => boolean | string | void | Promise<boolean | string | void>
  trigger?: BzFormTrigger
}

export type BzFormRules = Record<string, BzFormRule | BzFormRule[]>

export function isEmptyBzFormValue(value: unknown): boolean {
  if (value === undefined || value === null) return true
  if (typeof value === 'string') return value.length === 0
  if (Array.isArray(value)) return value.length === 0
  return false
}

function fail(message: string | undefined, fallback: string): string {
  return message && message.trim().length > 0 ? message : fallback
}

/** 按规则声明顺序执行；返回首个错误消息，全部通过返回 null */
export async function runBzValidationRules(
  value: unknown,
  rules: BzFormRule[],
  model: Record<string, unknown>,
  label = '字段',
): Promise<string | null> {
  const empty = isEmptyBzFormValue(value)
  for (const rule of rules) {
    if (rule.required && empty) {
      return fail(rule.message, `${label}不能为空`)
    }
    if (!empty && rule.min !== undefined) {
      const num = typeof value === 'number' ? value : undefined
      const size = num !== undefined ? num : Array.isArray(value) ? value.length : String(value).length
      if (size < rule.min) {
        const text = num !== undefined ? `${label}不能小于${rule.min}` : `${label}长度不能少于${rule.min}`
        return fail(rule.message, text)
      }
    }
    if (!empty && rule.max !== undefined) {
      const num = typeof value === 'number' ? value : undefined
      const size = num !== undefined ? num : Array.isArray(value) ? value.length : String(value).length
      if (size > rule.max) {
        const text = num !== undefined ? `${label}不能大于${rule.max}` : `${label}长度不能超过${rule.max}`
        return fail(rule.message, text)
      }
    }
    if (!empty && rule.pattern) {
      rule.pattern.lastIndex = 0
      if (!rule.pattern.test(String(value))) {
        return fail(rule.message, `${label}格式不正确`)
      }
    }
    if (rule.validator) {
      try {
        const result = await rule.validator(value, model)
        if (typeof result === 'string') {
          return fail(result, `${label}校验失败`)
        }
        if (result === false) {
          return fail(rule.message, `${label}校验失败`)
        }
      } catch {
        return fail(rule.message, `${label}校验失败`)
      }
    }
  }
  return null
}

export function normalizeBzFormRuleList(input: BzFormRule | BzFormRule[] | undefined): BzFormRule[] {
  if (!input) return []
  return Array.isArray(input) ? input : [input]
}
