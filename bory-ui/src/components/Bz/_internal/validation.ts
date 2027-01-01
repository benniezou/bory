/**
 * BZ 表单校验引擎（_internal 单源）
 * 规则面与 Element Plus FormItemRule（async-validator）结构兼容：
 * required / min / max / len / pattern / type / enum / whitespace / trigger(单个或数组) /
 * message(字符串或函数) / validator(callback 式与 Promise 式)。
 *
 * 兼容约束（既有契约，不得破坏）：
 *   - `validator` 声明参数 ≤ 2 视为 BZ 传统形态 `(value, model)`；throw / reject 不外泄
 *     异常消息，统一回落 rule.message / 「{label}校验失败」兜底（门禁纯逻辑口径，EP 会取
 *     Error.message —— 分歧已登记为决策项）；
 *   - `validator` 声明参数 ≥ 3 视为 EP 形态 `(rule, value, callback, source, options)`，
 *     以 `callback(error?)` 结算；同步 throw / 返回 rejected Promise 的 Error.message 作为错误消息。
 */

/** 可单值可数组（EP Arrayable 等价） */
export type BzArrayable<T> = T | T[]

export type BzFormTrigger = 'blur' | 'change' | 'submit'

/** async-validator DataType 的子集 + 开放字符串（与 EP FormItemRule.type 兼容） */
export type BzRuleType =
  | 'string'
  | 'number'
  | 'boolean'
  | 'array'
  | 'object'
  | 'integer'
  | 'float'
  | 'regexp'
  | 'email'
  | 'url'
  | 'date'
  | 'enum'
  | (string & {})

export interface BzRuleMessageParams {
  field?: string
  fullField?: string
  value?: unknown
  type?: string
}

/** 传给 EP 形态 validator 的规则元信息（async-validator rule 对象的最小等价） */
export interface BzRuleMeta {
  field?: string
  fullField?: string
  required?: boolean
  message?: string
  type?: string
  trigger?: BzFormTrigger | string | Array<BzFormTrigger | string>
}

/** BZ 传统 validator：(value, model) → 结果同步/Promise */
export type BzLegacyRuleValidator = (
  value: unknown,
  model: Record<string, unknown>,
) => boolean | string | void | Promise<boolean | string | void>

/** EP 形态 validator：(rule, value, callback, source, options)，callback(error?) 结算 */
export type BzCallbackRuleValidator = (
  rule: BzRuleMeta,
  value: unknown,
  callback: (error?: string | Error) => void,
  source?: Record<string, unknown>,
  options?: unknown,
) => void | Promise<void>

/**
 * validator 双形态类型面。用联合而非重载接口：重载接口要求调用方函数同时覆盖两个签名，
 * 3 参 callback 式会被 2 参传统签名拒配。代价是单参箭头函数失去上下文参数推断
 * （showcase 处补显式标注；业务 survey 中内联 validator 均已自带标注）。
 */
export type BzRuleValidator = BzCallbackRuleValidator | BzLegacyRuleValidator

export interface BzFormItemRule {
  required?: boolean
  message?: string | ((params: BzRuleMessageParams) => string)
  min?: number
  max?: number
  len?: number
  pattern?: RegExp | string
  type?: BzRuleType
  enum?: readonly unknown[]
  whitespace?: boolean
  trigger?: BzFormTrigger | string | Array<BzFormTrigger | string>
  validator?: BzRuleValidator
  /** 运行时注入的字段路径（EP rule.field / rule.fullField） */
  field?: string
  fullField?: string
}

/** 历史名称，保持既有引用不断链；语义与新 BzFormItemRule 相同 */
export type BzFormRule = BzFormItemRule

/** 与 EP FormRules<T> 等价：字段名 → 单规则或规则数组（Partial 允许缺省） */
export type BzFormRules<T extends string = string> = Partial<
  Record<T, BzArrayable<BzFormItemRule>>
>

export function isEmptyBzFormValue(value: unknown): boolean {
  if (value === undefined || value === null) return true
  if (typeof value === 'string') return value.length === 0
  if (Array.isArray(value)) return value.length === 0
  return false
}

function fail(message: BzFormItemRule['message'], fallback: string, params?: BzRuleMessageParams): string {
  const resolved = typeof message === 'function' ? message(params ?? {}) : message
  return resolved && resolved.trim().length > 0 ? resolved : fallback
}

/** trigger 归一：单值或数组 → 数组；空视为任意时机执行 */
export function normalizeBzFormTriggers(
  trigger: BzFormItemRule['trigger'],
): Array<BzFormTrigger | string> {
  if (trigger === undefined || trigger === null) return []
  return Array.isArray(trigger) ? trigger : [trigger]
}

/** 按触发时机筛选规则：submit 执行全部；无 trigger 的规则任意时机执行 */
export function matchBzFormRules(
  rules: BzFormItemRule[],
  trigger?: BzFormTrigger,
): BzFormItemRule[] {
  if (!trigger || trigger === 'submit') return rules
  return rules.filter((rule) => {
    const triggers = normalizeBzFormTriggers(rule.trigger)
    return triggers.length === 0 || triggers.includes(trigger)
  })
}

const EMAIL_RE = /^[\w.!#$%&'*+/=?^`{|}~-]+@[A-Za-z0-9-]+(?:\.[A-Za-z0-9-]+)+$/
const URL_RE = /^[a-zA-Z][a-zA-Z0-9+.-]*:(\/\/)?[^\s]+$/

/** async-validator 内置类型校验；通过返回 null，失败返回 true */
function mismatchBzRuleType(type: string, value: unknown): boolean {
  switch (type) {
    case 'string':
      return typeof value !== 'string'
    case 'number':
      // 与 async-validator 对齐：非有限数值即失败
      return !(typeof value === 'number' && !Number.isNaN(value))
    case 'boolean':
      return typeof value !== 'boolean'
    case 'array':
      return !Array.isArray(value)
    case 'object':
      return !(typeof value === 'object' && value !== null && !Array.isArray(value))
    case 'integer':
      return !(typeof value === 'number' && Number.isInteger(value))
    case 'float':
      return !(typeof value === 'number' && !Number.isNaN(value) && !Number.isInteger(value))
    case 'regexp':
      if (value instanceof RegExp) return false
      if (typeof value !== 'string') return true
      try {
        new RegExp(value)
        return false
      } catch {
        return true
      }
    case 'email':
      return !(typeof value === 'string' && EMAIL_RE.test(value))
    case 'url':
      return !(typeof value === 'string' && URL_RE.test(value))
    default:
      return false
  }
}

const BZ_TYPE_FALLBACK: Record<string, string> = {
  string: '不是字符串',
  number: '不是数字',
  boolean: '不是布尔值',
  array: '不是数组',
  object: '不是对象',
  integer: '不是整数',
  float: '不是小数',
  email: '邮箱格式不正确',
  url: 'URL 格式不正确',
  regexp: '不是合法正则',
}

/** 按规则声明顺序执行；返回首个错误消息，全部通过返回 null */
export async function runBzValidationRules(
  value: unknown,
  rules: BzFormRule[],
  model: Record<string, unknown>,
  label = '字段',
  fieldPath?: string,
): Promise<string | null> {
  const messageParams = (type?: string): BzRuleMessageParams => ({
    field: fieldPath,
    fullField: fieldPath,
    value,
    type,
  })
  const empty = isEmptyBzFormValue(value)
  for (const rule of rules) {
    if (rule.required) {
      const whitespaceEmpty =
        Boolean(rule.whitespace) && typeof value === 'string' && value.trim().length === 0
      if (empty || whitespaceEmpty) {
        return fail(rule.message, `${label}不能为空`, messageParams(rule.type))
      }
    }
    if (rule.len !== undefined && !empty) {
      const size = Array.isArray(value) ? value.length : String(value).length
      if (size !== rule.len) {
        return fail(
          rule.message,
          `${label}长度必须为${rule.len}`,
          messageParams(rule.type),
        )
      }
    }
    if (!empty && rule.min !== undefined) {
      const num = typeof value === 'number' ? value : undefined
      const size = num !== undefined ? num : Array.isArray(value) ? value.length : String(value).length
      if (size < rule.min) {
        const text = num !== undefined ? `${label}不能小于${rule.min}` : `${label}长度不能少于${rule.min}`
        return fail(rule.message, text, messageParams(rule.type))
      }
    }
    if (!empty && rule.max !== undefined) {
      const num = typeof value === 'number' ? value : undefined
      const size = num !== undefined ? num : Array.isArray(value) ? value.length : String(value).length
      if (size > rule.max) {
        const text = num !== undefined ? `${label}不能大于${rule.max}` : `${label}长度不能超过${rule.max}`
        return fail(rule.message, text, messageParams(rule.type))
      }
    }
    if (!empty && rule.type && rule.type !== 'enum' && mismatchBzRuleType(rule.type, value)) {
      return fail(rule.message, `${label}${BZ_TYPE_FALLBACK[rule.type] ?? '类型不正确'}`, messageParams(rule.type))
    }
    if (!empty && rule.enum && !rule.enum.includes(value)) {
      return fail(rule.message, `${label}取值必须在允许范围内`, messageParams(rule.type))
    }
    if (!empty && rule.pattern) {
      const re = typeof rule.pattern === 'string' ? new RegExp(rule.pattern) : rule.pattern
      re.lastIndex = 0
      if (!re.test(String(value))) {
        return fail(rule.message, `${label}格式不正确`, messageParams(rule.type))
      }
    }
    if (rule.validator) {
      const meta: BzRuleMeta = {
        field: fieldPath,
        fullField: fieldPath,
        required: rule.required,
        message: typeof rule.message === 'function' ? undefined : rule.message,
        type: rule.type,
        trigger: rule.trigger,
      }
      const isCallbackForm = rule.validator.length >= 3
      try {
        if (isCallbackForm) {
          const cbValidator = rule.validator as BzCallbackRuleValidator
          const message = await new Promise<string | null>((resolve, reject) => {
            let settled = false
            const done = (error?: string | Error) => {
              if (settled) return
              settled = true
              if (error === undefined || error === null) resolve(null)
              else if (typeof error === 'string') resolve(error)
              else resolve(error.message || '校验失败')
            }
            try {
              const returned = cbValidator(meta, value, done, model, {})
              if (returned && typeof (returned as Promise<void>).then === 'function') {
                ;(returned as Promise<void>).then(
                  () => done(),
                  (err: unknown) => reject(err),
                )
              } else if (!settled) {
                // 同步回调形态：函数返回时未结算视为通过（EP 会永久挂起，这里取"更好"侧）
                done()
              }
            } catch (err) {
              reject(err)
            }
          })
          if (message !== null) {
            return message || fail(rule.message, `${label}校验失败`, messageParams(rule.type))
          }
        } else {
          const legacy = rule.validator as BzLegacyRuleValidator
          const result = await legacy(value, model)
          if (typeof result === 'string') {
            return result.trim().length > 0 ? result : fail(rule.message, `${label}校验失败`, messageParams(rule.type))
          }
          if (result === false) {
            return fail(rule.message, `${label}校验失败`, messageParams(rule.type))
          }
        }
      } catch (err) {
        if (isCallbackForm && err instanceof Error && err.message.trim().length > 0) {
          // callback 形态：throw 等同 callback(err)，Error.message 优先（async-validator 语义）
          return err.message
        }
        // 传统形态：沿用 rule.message / 兜底文案，不外泄内部异常消息（门禁纯逻辑口径）
        return fail(rule.message, `${label}校验失败`, messageParams(rule.type))
      }
    }
  }
  return null
}

export function normalizeBzFormRuleList(input: BzFormRule | BzFormRule[] | undefined): BzFormRule[] {
  if (!input) return []
  return Array.isArray(input) ? input : [input]
}

/** 点路径 / 数组下标路径（如 a.b.c、list[0].x）拆分为段序列 */
export function parseBzFieldPath(path: string): string[] {
  const segments: string[] = []
  const re = /[^.[\]]+/g
  let match: RegExpExecArray | null
  while ((match = re.exec(path)) !== null) segments.push(match[0])
  return segments
}

/** 按路径读取模型值；缺失中间层返回 undefined（EP getPropByPath 等价） */
export function getBzPathValue(model: Record<string, unknown>, path: string): unknown {
  let current: unknown = model
  for (const segment of parseBzFieldPath(path)) {
    if (current === null || typeof current !== 'object') return undefined
    current = (current as Record<string, unknown>)[segment]
  }
  return current
}

/**
 * 按路径写回模型值。不强造缺失的中间层（重置语义下结构应由业务模型保证）；
 * 成功返回 true，路径中断返回 false。
 */
export function setBzPathValue(model: Record<string, unknown>, path: string, value: unknown): boolean {
  const segments = parseBzFieldPath(path)
  if (segments.length === 0) return false
  let current: unknown = model
  for (let i = 0; i < segments.length - 1; i += 1) {
    if (current === null || typeof current !== 'object') return false
    current = (current as Record<string, unknown>)[segments[i]]
  }
  if (current === null || typeof current !== 'object') return false
  ;(current as Record<string, unknown>)[segments[segments.length - 1]] = value
  return true
}
