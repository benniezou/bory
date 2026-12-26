import type { InspRow } from '@/types/eam/insp'

export type KvValueType = 'TEXT' | 'NUMBER' | 'BOOLEAN'

export interface InspKvRow {
  key: string
  valueType: KvValueType
  value: string
}

export interface InspKvState {
  rows: InspKvRow[]
  hidden: Record<string, unknown>
  legacyRaw: string
}

export interface KvBuildResult {
  ok: boolean
  json: string
  message: string
}

export function emptyKvState(): InspKvState {
  return { rows: [], hidden: {}, legacyRaw: '' }
}

export interface RowCollectResult {
  ok: boolean
  message: string
  rows: InspRow[]
}

export function clearReactive(target: Record<string, any>): void {
  Object.keys(target).forEach((key) => {
    delete target[key]
  })
}

export function safeNumber(value: unknown, fallback = 0): number {
  if (value === null || value === undefined || value === '') return fallback
  const parsed = Number(value)
  return Number.isFinite(parsed) ? parsed : fallback
}

export function optionalFlagCell(value: unknown): number | '' {
  const flag = parseOptionalFlag(value)
  return flag === undefined ? '' : flag
}

export function inheritedFlag(value: unknown): number | undefined {
  if (value === '' || value === null || value === undefined) return undefined
  return flagInt(value, 0)
}

export function passThroughJson(value: unknown): unknown {
  if (value === null || value === undefined) return null
  if (typeof value === 'string') return value.trim() ? value : null
  return value
}

export function emptyToNull(value: unknown): string | null {
  if (value === null || value === undefined) return null
  const text = String(value).trim()
  return text ? text : null
}

let localKeySeed = 0

export function nextLocalKey(prefix = 'row'): string {
  localKeySeed += 1
  return `${prefix}-${localKeySeed}`
}

export function parseJsonObject(raw: unknown): Record<string, unknown> | null {
  if (raw === null || raw === undefined) return {}
  if (typeof raw === 'object' && !Array.isArray(raw)) {
    return raw as Record<string, unknown>
  }
  if (typeof raw !== 'string') return null
  const text = raw.trim()
  if (!text) return {}
  try {
    const parsed: unknown = JSON.parse(text)
    if (parsed && typeof parsed === 'object' && !Array.isArray(parsed)) {
      return parsed as Record<string, unknown>
    }
    return null
  } catch {
    return null
  }
}

export function readKvState(raw: unknown): InspKvState {
  const state = emptyKvState()
  if (raw === null || raw === undefined) return state
  let value: unknown = raw
  if (typeof raw === 'string') {
    const text = raw.trim()
    if (!text) return state
    try {
      value = JSON.parse(text)
    } catch {
      state.rows = [{ key: 'content', valueType: 'TEXT', value: text }]
      return state
    }
  }
  if (value && typeof value === 'object' && !Array.isArray(value)) {
    Object.entries(value as Record<string, unknown>).forEach(([key, item]) => {
      if (typeof item === 'string') {
        state.rows.push({ key, valueType: 'TEXT', value: item })
      } else if (typeof item === 'number' || typeof item === 'bigint') {
        state.rows.push({ key, valueType: 'NUMBER', value: String(item) })
      } else if (typeof item === 'boolean') {
        state.rows.push({ key, valueType: 'BOOLEAN', value: item ? 'true' : 'false' })
      } else {
        state.hidden[key] = item
      }
    })
    return state
  }
  state.legacyRaw = JSON.stringify(value)
  return state
}

const DECIMAL_PATTERN = /^[+-]?(\d+(\.\d*)?|\.\d+)([eE][+-]?\d+)?$/

function parseDecimalText(raw: string): { ok: boolean; value: number } {
  const text = raw.trim()
  if (!text || !DECIMAL_PATTERN.test(text)) return { ok: false, value: 0 }
  const value = Number(text)
  if (!Number.isFinite(value)) return { ok: false, value: 0 }
  return { ok: true, value }
}

function fail(message: string): KvBuildResult {
  return { ok: false, json: '', message }
}

export function buildKvConfig(
  state: InspKvState | null | undefined,
  label: string,
  base?: Record<string, unknown>
): KvBuildResult {
  const result: Record<string, unknown> = {}
  if (base) {
    Object.entries(base).forEach(([key, value]) => {
      if (value !== undefined) result[key] = value
    })
  }
  if (state?.hidden) {
    Object.entries(state.hidden).forEach(([key, value]) => {
      if (!(key in result)) result[key] = value
    })
  }
  const rows = state?.rows ?? []
  const hasRows = rows.some((row) => String(row.key ?? '').trim() !== '' || String(row.value ?? '').trim() !== '')
  if (state?.legacyRaw && hasRows) {
    return fail(`${label}存在旧格式配置，请先清空旧格式配置后再编辑`)
  }
  if (!hasRows) {
    if (state?.legacyRaw && Object.keys(result).length === 0) {
      return { ok: true, json: state.legacyRaw, message: '' }
    }
    const keys = Object.keys(result)
    return { ok: true, json: keys.length > 0 ? JSON.stringify(result) : '', message: '' }
  }
  const seen = new Set<string>(Object.keys(result))
  for (let index = 0; index < rows.length; index += 1) {
    const row = rows[index]
    const key = String(row.key ?? '').trim()
    const rawValue = String(row.value ?? '')
    if (!key && !rawValue.trim()) continue
    if (!key) return fail(`${label}第 ${index + 1} 行缺少参数名`)
    if (seen.has(key)) return fail(`${label}参数名重复：${key}`)
    seen.add(key)
    if (row.valueType === 'NUMBER') {
      const parsed = parseDecimalText(rawValue)
      if (!parsed.ok) return fail(`${label}「${key}」必须为合法数字`)
      result[key] = parsed.value
    } else if (row.valueType === 'BOOLEAN') {
      const normalized = rawValue.trim().toLowerCase()
      if (normalized !== 'true' && normalized !== 'false') return fail(`${label}「${key}」必须选择是或否`)
      result[key] = normalized === 'true'
    } else {
      result[key] = rawValue
    }
  }
  return { ok: true, json: JSON.stringify(result), message: '' }
}

export function parseOptionalFlag(value: unknown): number | undefined {
  if (value === true || value === 1 || value === '1' || value === 'true') return 1
  if (value === false || value === 0 || value === '0' || value === 'false') return 0
  return undefined
}

export function flagInt(value: unknown, fallback = 0): number {
  return parseOptionalFlag(value) ?? fallback
}

export function parseStringArrayJson(raw: unknown): string[] {
  let value: unknown = raw
  if (typeof raw === 'string') {
    const text = raw.trim()
    if (!text) return []
    try {
      value = JSON.parse(text)
    } catch {
      return []
    }
  }
  if (!Array.isArray(value)) return []
  return value
    .filter((item) => item !== null && item !== undefined)
    .map((item) => String(item))
}

export function parseIntegerArrayJson(raw: unknown): number[] {
  return parseStringArrayJson(raw)
    .map((item) => Number(item))
    .filter((item) => Number.isInteger(item))
}

// ---------------------------------------------------------------- 控件配置
export interface FieldConfigDraft {
  placeholder: string
  min: string
  max: string
  precision: string
  minLength: string
  maxLength: string
  rows: string
  trueLabel: string
  falseLabel: string
  minDate: string
  maxDate: string
  extra: InspKvState
}

const FIELD_CONFIG_KEYS = [
  'placeholder',
  'min',
  'max',
  'precision',
  'minLength',
  'maxLength',
  'rows',
  'trueLabel',
  'falseLabel',
  'minDate',
  'maxDate'
]

export function emptyFieldConfigDraft(): FieldConfigDraft {
  return {
    placeholder: '',
    min: '',
    max: '',
    precision: '',
    minLength: '',
    maxLength: '',
    rows: '',
    trueLabel: '',
    falseLabel: '',
    minDate: '',
    maxDate: '',
    extra: emptyKvState()
  }
}

export function readFieldConfig(raw: unknown): FieldConfigDraft {
  const draft = emptyFieldConfigDraft()
  const parsed = parseJsonObject(raw)
  if (parsed) {
    const rest: Record<string, unknown> = {}
    Object.entries(parsed).forEach(([key, value]) => {
      if (!FIELD_CONFIG_KEYS.includes(key)) {
        rest[key] = value
        return
      }
      if (value === null || value === undefined) return
      if (key === 'placeholder') draft.placeholder = String(value)
      else if (key === 'min') draft.min = String(value)
      else if (key === 'max') draft.max = String(value)
      else if (key === 'precision') draft.precision = String(value)
      else if (key === 'minLength') draft.minLength = String(value)
      else if (key === 'maxLength') draft.maxLength = String(value)
      else if (key === 'rows') draft.rows = String(value)
      else if (key === 'trueLabel') draft.trueLabel = String(value)
      else if (key === 'falseLabel') draft.falseLabel = String(value)
      else if (key === 'minDate') draft.minDate = String(value)
      else if (key === 'maxDate') draft.maxDate = String(value)
    })
    if (Object.keys(rest).length > 0) draft.extra = readKvState(rest)
  } else if (raw !== null && raw !== undefined && !(typeof raw === 'string' && !raw.trim())) {
    draft.extra = readKvState(raw)
  }
  return draft
}

function parseNonNegativeInteger(raw: string, message: string): { ok: boolean; value: number; message: string } {
  const text = raw.trim()
  if (!text) return { ok: true, value: 0, message: '' }
  if (!/^\d+$/.test(text)) return { ok: false, value: 0, message }
  return { ok: true, value: Number(text), message: '' }
}

export function buildFieldConfig(draft: FieldConfigDraft, dataType: string): KvBuildResult {
  const base: Record<string, unknown> = {}
  const type = String(dataType || '').toUpperCase()
  const placeholder = draft.placeholder.trim()
  if (placeholder) base.placeholder = placeholder
  if (type === 'NUMBER') {
    const minText = draft.min.trim()
    const maxText = draft.max.trim()
    let minValue: number | undefined
    let maxValue: number | undefined
    if (minText) {
      const parsed = parseDecimalText(minText)
      if (!parsed.ok) return fail('控件配置：最小值必须为合法数字')
      minValue = parsed.value
      base.min = minValue
    }
    if (maxText) {
      const parsed = parseDecimalText(maxText)
      if (!parsed.ok) return fail('控件配置：最大值必须为合法数字')
      maxValue = parsed.value
      base.max = maxValue
    }
    if (minValue !== undefined && maxValue !== undefined && minValue > maxValue) {
      return fail('控件配置：最小值不能大于最大值')
    }
    const precisionText = draft.precision.trim()
    if (precisionText) {
      const parsed = parseNonNegativeInteger(precisionText, '控件配置：小数位数必须为非负整数')
      if (!parsed.ok) return fail(parsed.message)
      base.precision = parsed.value
    }
  } else if (type === 'TEXT') {
    const minLengthText = draft.minLength.trim()
    const maxLengthText = draft.maxLength.trim()
    let minLength: number | undefined
    let maxLength: number | undefined
    if (minLengthText) {
      const parsed = parseNonNegativeInteger(minLengthText, '控件配置：最小长度必须为非负整数')
      if (!parsed.ok) return fail(parsed.message)
      minLength = parsed.value
      base.minLength = minLength
    }
    if (maxLengthText) {
      const parsed = parseNonNegativeInteger(maxLengthText, '控件配置：最大长度必须为非负整数')
      if (!parsed.ok) return fail(parsed.message)
      maxLength = parsed.value
      base.maxLength = maxLength
    }
    if (minLength !== undefined && maxLength !== undefined && minLength > maxLength) {
      return fail('控件配置：最小长度不能大于最大长度')
    }
    const rowsText = draft.rows.trim()
    if (rowsText) {
      const parsed = parseNonNegativeInteger(rowsText, '控件配置：显示行数必须为正整数')
      if (!parsed.ok) return fail(parsed.message)
      if (parsed.value <= 0) return fail('控件配置：显示行数必须为正整数')
      base.rows = parsed.value
    }
  } else if (type === 'BOOLEAN') {
    if (draft.trueLabel.trim()) base.trueLabel = draft.trueLabel.trim()
    if (draft.falseLabel.trim()) base.falseLabel = draft.falseLabel.trim()
  } else if (type === 'DATE' || type === 'DATETIME') {
    const minDate = draft.minDate.trim()
    const maxDate = draft.maxDate.trim()
    if (minDate) base.minDate = minDate
    if (maxDate) base.maxDate = maxDate
    if (minDate && maxDate && minDate > maxDate) {
      return fail('控件配置：最早时间不能晚于最晚时间')
    }
  }
  if (draft.extra.legacyRaw && Object.keys(base).length > 0) {
    return fail('控件配置存在旧格式内容，请先清空旧格式配置后再编辑')
  }
  return buildKvConfig(draft.extra, '控件扩展配置', base)
}

// ---------------------------------------------------------------- 规则表达式配置
export interface RuleExpressionUi {
  exprAbnormalValues: string[]
  exprNormalValues: string[]
  exprMin: string
  exprMax: string
  exprMinInclusive: number
  exprMaxInclusive: number
  exprOperator: string
  exprValue: string
  exprValue2: string
  exprExtra: Record<string, unknown>
}

const RULE_OPERATORS = ['GT', 'GTE', 'LT', 'LTE', 'EQ', 'NE', 'BETWEEN', 'NOT_BETWEEN']

function toStringArray(value: unknown): string[] {
  if (Array.isArray(value)) {
    return value
      .filter((item) => item !== null && item !== undefined)
      .map((item) => String(item))
      .filter((item) => item.trim() !== '')
  }
  if (typeof value === 'string') return value.trim() ? [value] : []
  if (typeof value === 'number' || typeof value === 'boolean') return [String(value)]
  return []
}

function uniqueTrimmedStrings(value: unknown): string[] {
  const seen = new Set<string>()
  const result: string[] = []
  toStringArray(value).forEach((item) => {
    const text = item.trim()
    if (!text || seen.has(text)) return
    seen.add(text)
    result.push(text)
  })
  return result
}

function managedExpressionKeys(ruleType: string): string[] {
  if (ruleType === 'OPTION') return ['abnormalValues', 'abnormalValue', 'normalValues']
  if (ruleType === 'NUMBER') return ['min', 'max', 'minInclusive', 'maxInclusive']
  if (ruleType === 'EXPRESSION') return ['operator', 'value', 'value2']
  return []
}

export function parseRuleConfig(row: InspRow): RuleExpressionUi {
  const ui: RuleExpressionUi = {
    exprAbnormalValues: [],
    exprNormalValues: [],
    exprMin: '',
    exprMax: '',
    exprMinInclusive: 1,
    exprMaxInclusive: 1,
    exprOperator: 'GT',
    exprValue: '',
    exprValue2: '',
    exprExtra: {}
  }
  const ruleType = String(row?.ruleType || 'OPTION').toUpperCase()
  let expr: Record<string, unknown> = {}
  const raw = row?.ruleExpression
  if (typeof raw === 'string') {
    const text = raw.trim()
    if (text) {
      try {
        const parsed: unknown = JSON.parse(text)
        if (parsed && typeof parsed === 'object' && !Array.isArray(parsed)) {
          expr = parsed as Record<string, unknown>
        }
      } catch {
        expr = {}
      }
    }
  } else if (raw && typeof raw === 'object' && !Array.isArray(raw)) {
    expr = raw as Record<string, unknown>
  }
  const extra: Record<string, unknown> = { ...expr }
  if (ruleType === 'OPTION') {
    const abnormal = toStringArray(expr.abnormalValues)
    const single = typeof expr.abnormalValue === 'string' ? expr.abnormalValue.trim() : ''
    if (single && !abnormal.includes(single)) abnormal.push(single)
    ui.exprAbnormalValues = abnormal
    ui.exprNormalValues = toStringArray(expr.normalValues)
    delete extra.abnormalValues
    delete extra.abnormalValue
    delete extra.normalValues
  } else if (ruleType === 'NUMBER') {
    ui.exprMin = expr.min === null || expr.min === undefined ? '' : String(expr.min)
    ui.exprMax = expr.max === null || expr.max === undefined ? '' : String(expr.max)
    const minInclusive = parseOptionalFlag(expr.minInclusive)
    const maxInclusive = parseOptionalFlag(expr.maxInclusive)
    ui.exprMinInclusive = minInclusive === undefined ? 1 : minInclusive
    ui.exprMaxInclusive = maxInclusive === undefined ? 1 : maxInclusive
    delete extra.min
    delete extra.max
    delete extra.minInclusive
    delete extra.maxInclusive
  } else if (ruleType === 'EXPRESSION') {
    ui.exprOperator = expr.operator === null || expr.operator === undefined
      ? 'GT'
      : String(expr.operator).toUpperCase()
    ui.exprValue = expr.value === null || expr.value === undefined ? '' : String(expr.value)
    ui.exprValue2 = expr.value2 === null || expr.value2 === undefined ? '' : String(expr.value2)
    delete extra.operator
    delete extra.value
    delete extra.value2
  }
  ui.exprExtra = extra
  return ui
}

export function buildRuleExpression(row: InspRow): KvBuildResult {
  const ruleType = String(row.ruleType || 'OPTION').trim().toUpperCase()
  const expr: Record<string, unknown> = { ...((row.exprExtra as Record<string, unknown>) || {}) }
  managedExpressionKeys(ruleType).forEach((key) => delete expr[key])
  if (ruleType === 'OPTION') {
    const abnormalValues = uniqueTrimmedStrings(row.exprAbnormalValues)
    const normalValues = uniqueTrimmedStrings(row.exprNormalValues)
    if (abnormalValues.length === 0 && normalValues.length === 0) {
      return fail('请至少配置异常选项值或正常选项值')
    }
    if (abnormalValues.length > 0) expr.abnormalValues = abnormalValues
    if (normalValues.length > 0) expr.normalValues = normalValues
  } else if (ruleType === 'NUMBER') {
    const minText = String(row.exprMin ?? '').trim()
    const maxText = String(row.exprMax ?? '').trim()
    if (!minText && !maxText) return fail('请至少填写最小值或最大值')
    let minValue: number | undefined
    let maxValue: number | undefined
    if (minText) {
      const parsed = parseDecimalText(minText)
      if (!parsed.ok) return fail('最小值必须为合法数字')
      minValue = parsed.value
      expr.min = minValue
      expr.minInclusive = parseOptionalFlag(row.exprMinInclusive) !== 0
    }
    if (maxText) {
      const parsed = parseDecimalText(maxText)
      if (!parsed.ok) return fail('最大值必须为合法数字')
      maxValue = parsed.value
      expr.max = maxValue
      expr.maxInclusive = parseOptionalFlag(row.exprMaxInclusive) !== 0
    }
    if (minValue !== undefined && maxValue !== undefined) {
      if (minValue > maxValue) return fail('最小值不能大于最大值')
      if (minValue === maxValue && (!Boolean(expr.minInclusive) || !Boolean(expr.maxInclusive))) {
        return fail('最小值与最大值相等时必须包含边界')
      }
    }
  } else if (ruleType === 'EXPRESSION') {
    const operator = String(row.exprOperator || '').trim().toUpperCase()
    if (!RULE_OPERATORS.includes(operator)) return fail('请选择规则操作符')
    const valueText = String(row.exprValue ?? '').trim()
    if (!valueText) return fail('请填写比较值')
    const isBetween = operator === 'BETWEEN' || operator === 'NOT_BETWEEN'
    const value2Text = String(row.exprValue2 ?? '').trim()
    if (isBetween && !value2Text) return fail('区间比较必须填写结束值')
    expr.operator = operator
    if (operator === 'EQ' || operator === 'NE') {
      expr.value = valueText
    } else {
      const parsed = parseDecimalText(valueText)
      if (!parsed.ok) return fail('该操作符的比较值必须为合法数字')
      expr.value = parsed.value
    }
    if (isBetween) {
      const parsed = parseDecimalText(value2Text)
      if (!parsed.ok) return fail('区间结束值必须为合法数字')
      expr.value2 = parsed.value
    }
  } else {
    return fail('不支持的规则类型')
  }
  return { ok: true, json: JSON.stringify(expr), message: '' }
}
